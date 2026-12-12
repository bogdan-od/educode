package com.educode.educodeApi.controllers;

import com.educode.educodeApi.DTO.checker.CheckerDTO;
import com.educode.educodeApi.DTO.code.CodeExecuteDTO;
import com.educode.educodeApi.DTO.code.CodeTestDTO;
import com.educode.educodeApi.DTO.code.InteractiveResult;
import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.enums.TaskType;
import com.educode.educodeApi.exceptions.*;
import com.educode.educodeApi.lazyinit.HomeworkInclude;
import com.educode.educodeApi.lazyinit.PuzzleInclude;
import com.educode.educodeApi.mappers.CheckerMapper;
import com.educode.educodeApi.models.*;
import com.educode.educodeApi.properties.ContainerProperties;
import com.educode.educodeApi.repositories.DecisionRepository;
import com.educode.educodeApi.repositories.PuzzleDataRepository;
import com.educode.educodeApi.repositories.PuzzleRepository;
import com.educode.educodeApi.services.*;
import com.educode.educodeApi.utils.DoubleUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.validation.Valid;
import org.apache.coyote.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.util.Pair;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/code")
public class CodeController {

    private static final Logger log = LoggerFactory.getLogger(CodeController.class);

    @Autowired
    private UserService userService;
    @Autowired
    private PuzzleRepository puzzleRepository;
    @Autowired
    private PuzzleDataRepository puzzleDataRepository;
    @Autowired
    private DecisionService decisionService;
    @Autowired
    private ContainerExecutionService containerExecutionService;
    @Autowired
    private DecisionRepository decisionRepository;
    @Autowired
    private CompileQueueService compileQueueService;
    @Autowired
    private TaskExecutor taskExecutor;
    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private PuzzleService puzzleService;
    @Autowired
    private ContainerProperties containerProperties;
    @Autowired
    private CheckerMapper checkerMapper;
    @Autowired
    private ContainerExceptionMapper containerExceptionMapper;
    @Autowired
    private ApplicationEventPublisher eventPublisher;
    @Autowired
    private HomeworkService homeworkService;
    @Autowired
    private TreeNodeService treeNodeService;
    @Autowired
    private TreeNodeHierarchyService treeNodeHierarchyService;

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> executeCode(@RequestBody @Valid CodeExecuteDTO codeExecuteDTO) {
        if (!userService.isAuth()) {
            return ResponseEntity.status(401).build();
        }

        Map<String, Object> response = new HashMap<>();

        Long executionId = new Random().nextLong();

        compileQueueService.addToQueue(executionId);

        try {
            compileQueueService.waitForQueue(executionId);
        } catch (InterruptedException e) {
            compileQueueService.removeFromQueue(executionId);
            response.put("error", "Вихід за межі часу очікування");
            return ResponseEntity.ok(response);
        }

        String output = null;
        try {
            String[] spVals = codeExecuteDTO.getLanguage().split(":");
            output = containerExecutionService.runCode(spVals[0], spVals[1], codeExecuteDTO.getCode(), codeExecuteDTO.getInput(), containerProperties.getMemoryLimit(), containerProperties.getTimeLimit());
        } catch (ContainerException e) {
            var mapping = containerExceptionMapper.map(e);
            response.putAll(mapping.body());
            log.warn(e.getLogTemplate(), e.getLogArgs());
            return ResponseEntity.status(mapping.status()).body(response);
        } catch (Exception e) {
            response.put("message", "Несподівана помилка");
            return ResponseEntity.status(500).body(response);
        } finally {
            compileQueueService.removeFromQueue(executionId);
        }

        if (!response.containsKey("output"))
            response.put("output", output);
        return ResponseEntity.ok(response);
    }

    private static String normalizeOutput(String text) {
        String unixLineEndings = text.replace("\r\n", "\n");
        String withoutTrailingSpaces = unixLineEndings.replaceAll("[ \\t]+(?=\\n|$)", "");
        return withoutTrailingSpaces.replaceAll("\\n+$", "");
    }

    @PostMapping(value = "/test", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter testCode(@RequestBody @Valid CodeTestDTO codeTestDTO) throws IOException {
        return testCode(codeTestDTO, new SseEmitter(180000L));
    }

    SseEmitter testCode(CodeTestDTO codeTestDTO, SseEmitter emitter) throws IOException {

        User loggedUser = userService.getAuthUser();
        if (loggedUser == null) {
            emitter.send(SseEmitter.event().name("message").data("Щоб виконувати тестування ваших розв'язків, потрібно зареєструватися.").reconnectTime(3000));
            emitter.complete();
            return emitter;
        }

        Puzzle puzzle = puzzleService.findById(codeTestDTO.getPuzzleId(), Set.of(PuzzleInclude.PUZZLE_DATA, PuzzleInclude.CHECKER));
        if (puzzle == null || codeTestDTO.getPuzzleId() == null || codeTestDTO.getCode() == null || codeTestDTO.getLanguage() == null) {
            emitter.complete();
            return emitter;
        }

        if (codeTestDTO.getTreeNodeId() != null && codeTestDTO.getHomeworkId() != null) {
            throw new BadRequestException("Ви не можете одночасно дивитися задачу з вузла та домашнього завдання");
        }

        Homework homework = null;
        if (codeTestDTO.getHomeworkId() != null) {
            homework = homeworkService.findById(codeTestDTO.getHomeworkId(), Set.of(HomeworkInclude.GROUP));

            if (homework == null)
                throw new BadRequestError("Домашнє завдання за таким ID не знайдено");
            if (!Objects.equals(homework.getPuzzleId(), codeTestDTO.getPuzzleId()) || !homeworkService.isMember(homework, loggedUser))
                throw new BadRequestError("Ви не можете відправити цю задачу в це домашнє завдання");
            if (homeworkService.hasUserSubmitted(homework, loggedUser))
                throw new BadRequestError("Ви не можете знову відправити цю задачу в це домашнє завдання");
            if (homework.isDeadlinePassed())
                throw new BadRequestError("Строк здачі цього завдання минув");
            if (!homeworkService.hasPermission(homework, loggedUser, PermissionType.SUBMIT_DECISIONS))
                throw new ForbiddenError("В цій групі вам не дозволено відправляти рішення");
        }

        if (codeTestDTO.getTreeNodeId() != null) {
            TreeNode treeNode = treeNodeService.findById(codeTestDTO.getTreeNodeId());

            if (treeNode == null)
                throw new BadRequestException("Вузол за таким ID не знайдено");
            if (!treeNodeService.isMember(treeNode, loggedUser) || !treeNodeService.hasResource(treeNode, puzzle))
                throw new NotFoundError();
            if (!treeNodeService.hasPermission(treeNode, loggedUser, PermissionType.SUBMIT_DECISIONS))
                throw new ForbiddenError("В цій групі вам не дозволено відправляти рішення");
        }

        if (codeTestDTO.getHomeworkId() == null && codeTestDTO.getTreeNodeId() == null) {
            if (!Boolean.TRUE.equals(puzzle.getVisible())
                    && !Objects.equals(puzzle.getUser().getId(), loggedUser.getId())
                    && !loggedUser.hasPermission(PermissionType.VIEW_ALL_PUZZLES)) {
                throw new NotFoundError();
            }
            if (!puzzle.getEnabled()) {
                emitter.send(SseEmitter.event().name("message").data("Ця задача недоступна для нових рішень.").reconnectTime(3000));
                emitter.complete();
                return emitter;
            }
        }

        List<Decision> oldDecisions = decisionRepository.findAllByUserAndPuzzle(loggedUser, puzzle);

        LocalDateTime now = LocalDateTime.now();
        if (oldDecisions.stream().anyMatch(decision -> !decision.isFinished() && decision.getCreatedAt().isAfter(now.minusMinutes(10)))) {
            emitter.send(SseEmitter.event().name("message").data("Ви вже виконуєте тест").reconnectTime(3000));
            emitter.complete();
            return emitter;
        }

        Decision[] thisDecision = new Decision[1];
        thisDecision[0] = new Decision(null, codeTestDTO.getCode(), codeTestDTO.getLanguage(), 0.0f, loggedUser, puzzle, LocalDateTime.now(), false, false);
        thisDecision[0] = decisionService.start(thisDecision[0], homework == null ? null : homework.getId());

        compileQueueService.addToQueue(thisDecision[0].getId());

        try {
            compileQueueService.waitForQueue(thisDecision[0].getId());
        } catch (InterruptedException e) {
            decisionRepository.delete(thisDecision[0]);
            compileQueueService.removeFromQueue(thisDecision[0].getId());
            emitter.send(SseEmitter.event().name("message").data("Вихід за межі часу очікування").reconnectTime(3000));
            emitter.complete();
            return emitter;
        }

        taskExecutor.execute(() -> {
            SubmissionEvents events = new SubmissionEvents(emitter);
            boolean persisted = false;
            try {
                String[] spVals = codeTestDTO.getLanguage().split(":");
                float totalScore = 0.0f;
                boolean correct = false;
                if (puzzle.getTaskType() == TaskType.NON_INTERACTIVE || puzzle.getTaskType() == TaskType.OUTPUT_CHECKING) {
                    int i = 1;
                    List<PuzzleData> passedTests = new ArrayList<>();
                    List<Pair<PuzzleData, Float>> halfPassedTests = new ArrayList<>();

                    CheckerDTO checkerDTO = checkerMapper.toTechDTO(puzzle.getChecker());
                    try (DockerContainer userContainer = containerExecutionService.prepareForRun(spVals[0], spVals[1], codeTestDTO.getCode(), containerProperties.getMemoryLimit(), TaskType.OUTPUT_CHECKING);
                         DockerContainer checkerContainer = puzzle.getTaskType() == TaskType.NON_INTERACTIVE ? null : userContainer.prepareChecker(checkerDTO, containerProperties.getCheckerMemoryLimit())) {
                        for (PuzzleData puzzleData : puzzle.getPuzzleData()) {
                            try {
                                InteractiveResult result = null;
                                boolean isCorrect = false;
                                boolean isIncorrect = true;
                                if (puzzle.getTaskType() == TaskType.NON_INTERACTIVE || (puzzle.getTaskType() == TaskType.OUTPUT_CHECKING && puzzleData.getOutput() != null)) {
                                    String output = containerExecutionService.runCode(userContainer, puzzleData.getInput(), puzzle.getTimeLimit());
                                    isCorrect = puzzleData.getOutput() != null && normalizeOutput(output).equals(normalizeOutput(puzzleData.getOutput()));
                                    isIncorrect = !isCorrect;
                                } else if (puzzleData.getOutput() == null) {
                                    result = containerExecutionService.runCodeCheckingOutput(userContainer, checkerContainer, puzzleData.getInput(), puzzle.getTimeLimit(), checkerDTO);
                                    containerExceptionMapper.checkInteractiveResult(log, result, puzzle, thisDecision[0], loggedUser);
                                    isCorrect = result.getScore() == 100.0d;
                                    isIncorrect = result.getScore() == 0.0d;
                                }
                                if (isCorrect) {
                                    events.send("Test #" + i + " пройдено");
                                    passedTests.add(puzzleData);
                                } else {
                                    events.send("Test #" + i + " не пройдено" + (result != null ? " (" + DoubleUtils.format(result.getScore(), 2) + "%)" : ""));
                                    if (!isIncorrect) {
                                        halfPassedTests.add(Pair.of(puzzleData, result.getRealScore(puzzleData.getScore())));
                                    }
                                }
                                if (result != null && result.getMessage() != null && !result.getMessage().isBlank()) {
                                    events.send("Повідомлення від викладача: " + result.getMessage());
                                }
                            } catch (ContainerException | InteractiveResultParsingException e) {
                                var mapper = containerExceptionMapper.map(e);
                                containerExceptionMapper.act(e, thisDecision[0], puzzle.getChecker());
                                events.send("Test #" + i + " не пройдено. " + mapper.message());
                            } catch (Exception e) {
                                events.send("Test #" + i + " не пройдено, через несподівану помилку");
                            } finally {
                                i++;
                            }
                        }
                    } catch (ContainerCreateException e) {
                        events.send("Тестування не пройдено через те, що на сервері сталася технічна помилка");
                        throw e;
                    } catch (UnsupportedLanguageException e) {
                        events.send("Тестування не пройдено через те, що мова не підтримується на сервері");
                        throw e;
                    }

                    totalScore = passedTests.stream().map(PuzzleData::getScore).reduce(0f, Float::sum);
                    totalScore += halfPassedTests.stream().map(Pair::getSecond).reduce(0f, Float::sum);
                    if (!passedTests.isEmpty() || halfPassedTests.isEmpty()) {
                        events.send("Тести пройдено: " + passedTests.size() + "/" + puzzle.getPuzzleData().size());
                    }
                    if (!halfPassedTests.isEmpty()) {
                        events.send("Тести пройдено частково: " + halfPassedTests.size() + "/" + puzzle.getPuzzleData().size());
                    }

                    correct = passedTests.size() == puzzle.getPuzzleData().size();
                } else if (puzzle.getTaskType() == TaskType.FULL_INTERACTIVE) {
                    InteractiveResult result;
                    try {
                        result = containerExecutionService.runCodeInteractive(spVals[0], spVals[1], codeTestDTO.getCode(), containerProperties.getMemoryLimit(), puzzle.getTimeLimit(), checkerMapper.toTechDTO(puzzle.getChecker()));
                    } catch (ContainerException | InteractiveResultParsingException e) {
                        var mapper = containerExceptionMapper.map(e);
                        containerExceptionMapper.act(e, thisDecision[0], puzzle.getChecker());
                        events.send("Тестування не пройдено. " + mapper.message());
                        throw e;
                    }

                    if (result.getMessage() != null && !result.getMessage().isBlank()) {
                        events.send("Повідомлення від вчителя: " + result.getMessage());
                    }

                    containerExceptionMapper.checkInteractiveResult(log, result, puzzle, thisDecision[0], loggedUser);

                    totalScore = result.getRealScore(puzzle.getScore());

                    correct = totalScore == puzzle.getScore();
                }

                var rating = decisionService.finish(thisDecision[0], correct, totalScore);
                persisted = true;
                events.send("Загальна оцінка: " + DoubleUtils.format(totalScore, 1) + "/" + DoubleUtils.format(puzzle.getScore(), 1));
                if (rating.added() > 0) {
                    events.send("До рейтингу додано: " + rating.added());
                    events.send("Новий рейтинг: " + rating.total());
                }
            } catch (Exception e) {
                if (!persisted) {
                    decisionRepository.delete(thisDecision[0]);
                }
                if (e instanceof ContainerException ce)
                    log.warn(ce.getLogTemplate(), ce.getLogArgs());
                else
                    log.error("Error while testing: {}", e.getMessage(), e);
            } finally {
                compileQueueService.removeFromQueue(thisDecision[0].getId());
                events.complete();
            }
        });

        return emitter;
    }

    private static final class SubmissionEvents {
        private final SseEmitter emitter;
        private boolean disconnected;

        private SubmissionEvents(SseEmitter emitter) {
            this.emitter = emitter;
        }

        private void send(String message) {
            if (disconnected) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().name("message").data(message).reconnectTime(3000));
            } catch (IOException | IllegalStateException e) {
                disconnected = true;
                log.debug("SSE delivery stopped: {}", e.getMessage());
            }
        }

        private void complete() {
            if (!disconnected) {
                emitter.complete();
            }
        }
    }
}
