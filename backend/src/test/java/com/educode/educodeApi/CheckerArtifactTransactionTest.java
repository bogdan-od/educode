package com.educode.educodeApi;

import com.educode.educodeApi.DTO.checker.CheckerUpdateDTO;
import com.educode.educodeApi.models.Checker;
import com.educode.educodeApi.properties.CheckerProperties;
import com.educode.educodeApi.services.CheckerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckerArtifactTransactionTest extends AbstractIntegrationTest {
    @TempDir
    Path directory;

    @Autowired
    private CheckerProperties properties;
    @Autowired
    private CheckerService checkers;
    @Autowired
    private TransactionTemplate transactions;

    @Test
    void testRenameChecker_Success_KeepsArtifact() throws Exception {
        Path artifact = createArtifact("current");
        String originalBase = properties.getBasePath();
        Long userId = setupUser("checker-rename-test").getId();
        properties.setBasePath(directory.toString());
        try {
            var author = userRepository.findById(userId).orElseThrow();
            var checker = checkerRepository.save(new Checker(null, author, "current", 4, "cpp:14.2", "Original"));
            var update = new CheckerUpdateDTO("Renamed", checker.getLanguageId());
            checkers.renameChecker(checker.getId(), update);

            TestTransaction.flagForCommit();
            TestTransaction.end();

            assertEquals("Renamed", checkerRepository.findById(checker.getId()).orElseThrow().getName());
            assertEquals("code", Files.readString(artifact));
        } finally {
            properties.setBasePath(originalBase);
            if (!TestTransaction.isActive()) {
                transactions.executeWithoutResult(status -> userRepository.deleteById(userId));
            }
        }
    }

    @Test
    void testCommit_Success_DeletesPreviousArtifact() throws Exception {
        Path previous = createArtifact("current");
        Path replacement = createArtifact("replacement");
        String originalBase = properties.getBasePath();
        Long userId = setupUser("checker-replacement-test").getId();
        properties.setBasePath(directory.toString());
        try {
            var author = userRepository.findById(userId).orElseThrow();
            var checker = checkerRepository.save(new Checker(null, author, "current", 4, "cpp:14.2", "Original"));
            checkers.updateChecker(checker, new CheckerUpdateDTO("Replaced", checker.getLanguageId()), replacement.getParent());

            TestTransaction.flagForCommit();
            TestTransaction.end();

            assertEquals("replacement", checkerRepository.findById(checker.getId()).orElseThrow().getFilename());
            assertFalse(Files.exists(previous.getParent()));
            assertEquals("code", Files.readString(replacement));
        } finally {
            properties.setBasePath(originalBase);
            if (!TestTransaction.isActive()) {
                transactions.executeWithoutResult(status -> userRepository.deleteById(userId));
            }
        }
    }

    @Test
    void testRollback_Success_DeletesReplacement() throws Exception {
        Path current = createArtifact("current");
        Path replacement = createArtifact("replacement");
        String originalBase = properties.getBasePath();
        properties.setBasePath(directory.toString());
        try {
            var author = setupUser("checker-rollback-test");
            var checker = checkerRepository.save(new Checker(null, author, "current", 4, "cpp:14.2", "Original"));
            checkers.updateChecker(checker, new CheckerUpdateDTO("Renamed", checker.getLanguageId()), replacement.getParent());
            TestTransaction.end();

            assertTrue(Files.isRegularFile(current));
            assertFalse(Files.exists(replacement.getParent()));
        } finally {
            properties.setBasePath(originalBase);
        }
    }

    private Path createArtifact(String name) throws Exception {
        Path artifactDirectory = Files.createDirectory(directory.resolve(name));
        return Files.writeString(artifactDirectory.resolve("checker"), "code");
    }
}
