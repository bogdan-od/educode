package com.educode.educodeApi.controllers;

import com.educode.educodeApi.AbstractIntegrationTest;
import com.educode.educodeApi.DTO.code.CodeTestDTO;
import com.educode.educodeApi.models.PuzzleData;
import com.educode.educodeApi.repositories.DecisionRepository;
import com.educode.educodeApi.services.CompileQueueService;
import com.educode.educodeApi.services.ContainerExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

class CodeSubmissionStreamTest extends AbstractIntegrationTest {
    @Autowired
    private CodeController controller;
    @Autowired
    private DecisionRepository decisions;
    @Autowired
    private TransactionTemplate transactions;
    @MockBean
    private ContainerExecutionService execution;
    @SpyBean
    private CompileQueueService queue;

    @Test
    void testSubmission_Success_SavesDecisionOnDisconnect() throws Exception {
        var user = setupUser("disconnect-test");
        loginUser(user);
        var puzzle = createPuzzle("Disconnect test", user, true);
        puzzle.setScore(30f);
        puzzle.getPuzzleData().add(new PuzzleData(null, puzzle, "", "1", 30f));
        TestTransaction.flagForCommit();
        TestTransaction.end();

        var finished = new CountDownLatch(1);
        var deliveryAttempts = new AtomicInteger();
        try {
            doAnswer(invocation -> {
                invocation.callRealMethod();
                finished.countDown();
                return null;
            }).when(queue).removeFromQueue(anyLong());
            when(execution.runCode(any(), eq(""), anyFloat()))
                    .thenReturn("1");
            var request = new CodeTestDTO();
            request.setCode("print(1)");
            request.setLanguage("python:3.11");
            request.setPuzzleId(puzzle.getId());
            controller.testCode(request, new SseEmitter() {
                @Override
                public void send(SseEventBuilder builder) throws IOException {
                    deliveryAttempts.incrementAndGet();
                    throw new IOException("Client disconnected");
                }
            });

            assertTrue(finished.await(10, TimeUnit.SECONDS));
            assertEquals(1, deliveryAttempts.get());
            var decision = decisions.findAllByUserAndPuzzle(user, puzzle).getFirst();
            assertTrue(decision.isFinished());
            assertTrue(decision.isCorrect());
            assertEquals(30f, decision.getScore());
            assertEquals(30, userRepository.findById(user.getId()).orElseThrow().getRating());
        } finally {
            transactions.executeWithoutResult(status -> {
                puzzleRepository.deleteById(puzzle.getId());
                puzzleRepository.flush();
                userRepository.deleteById(user.getId());
            });
        }
    }

    @Test
    void testCompareOutput_Success_IgnoresLineEndings() throws Exception {
        var user = setupUser("normalize-test");
        loginUser(user);
        var puzzle = createPuzzle("Normalize test", user, true);
        puzzle.setScore(30f);
        puzzle.getPuzzleData().add(new PuzzleData(null, puzzle, "", "1\n", 30f));
        TestTransaction.flagForCommit();
        TestTransaction.end();

        var finished = new CountDownLatch(1);
        try {
            doAnswer(invocation -> {
                invocation.callRealMethod();
                finished.countDown();
                return null;
            }).when(queue).removeFromQueue(anyLong());
            when(execution.runCode(any(), eq(""), anyFloat()))
                    .thenReturn("1 \r\n\r\n");
            var request = new CodeTestDTO();
            request.setCode("print(1)");
            request.setLanguage("python:3.11");
            request.setPuzzleId(puzzle.getId());
            controller.testCode(request, new SseEmitter());

            assertTrue(finished.await(10, TimeUnit.SECONDS));
            var decision = decisions.findAllByUserAndPuzzle(user, puzzle).getFirst();
            assertTrue(decision.isCorrect());
        } finally {
            transactions.executeWithoutResult(status -> {
                puzzleRepository.deleteById(puzzle.getId());
                puzzleRepository.flush();
                userRepository.deleteById(user.getId());
            });
        }
    }
}
