package com.educode.educodeApi.utils;

import com.educode.educodeApi.events.CheckerCreatedEvent;
import com.educode.educodeApi.events.CheckerDeleteEvent;
import com.educode.educodeApi.events.CheckerUpdateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;
import java.nio.file.Paths;

@Component
public class CheckerEventListener {

    private static final Logger log = LoggerFactory.getLogger(CheckerEventListener.class);
    private final FileManagementUtil fileManagementUtil;

    public CheckerEventListener(FileManagementUtil fileManagementUtil) {
        this.fileManagementUtil = fileManagementUtil;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(CheckerCreatedEvent event) {

    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void afterRollback(CheckerCreatedEvent event) {
        try {
            fileManagementUtil.deleteDirectoryFiles(event.getCompiledFilePath());
            log.debug("Successfully deleted checker path TransactionPhase.AFTER_ROLLBACK: {}", event.getCompiledFilePath());
        } catch (IOException e) {
            log.error("Failed to delete compiled checker file ({}) for {}", event.getCompiledFilePath(), event.getId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(CheckerUpdateEvent event) {
        if (event.getOldCompiledFilePath().equals(event.getCompiledFilePath())) {
            return;
        }
        try {
            fileManagementUtil.deleteDirectoryFiles(event.getOldCompiledFilePath());
            log.debug("Successfully deleted old checker path TransactionPhase.AFTER_COMMIT: {}", event.getOldCompiledFilePath());
        } catch (IOException e) {
            log.error("Failed to delete compiled checker file ({}) for {}", event.getOldCompiledFilePath(), event.getId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void afterRollback(CheckerUpdateEvent event) {
        if (event.getOldCompiledFilePath().equals(event.getCompiledFilePath())) {
            return;
        }
        try {
            fileManagementUtil.deleteDirectoryFiles(event.getCompiledFilePath());
            log.debug("Successfully deleted checker path TransactionPhase.AFTER_ROLLBACK: {}", event.getCompiledFilePath());
        } catch (IOException e) {
            log.error("Failed to delete compiled checker file ({}) for {}", event.getCompiledFilePath(), event.getId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(CheckerDeleteEvent event) {
        try {
            fileManagementUtil.deleteDirectoryFiles(Paths.get(event.getCheckerDTO().path()));
            log.debug("Successfully deleted checker path TransactionPhase.AFTER_COMMIT after delete: {}", event.getCheckerDTO().path());
        } catch (IOException e) {
            log.error("Failed to delete compiled checker file \"{}\" after delete", event.getCheckerDTO().path(), e);
        }

        try {
            fileManagementUtil.deleteDirectoryFiles(Paths.get(event.getCheckerDTO().logPath()));
            log.debug("Successfully deleted checker log path TransactionPhase.AFTER_COMMIT after delete: {}", event.getCheckerDTO().logPath());
        } catch (IOException e) {
            log.error("Failed to delete log checker file \"{}\" after delete", event.getCheckerDTO().logPath(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void afterRollback(CheckerDeleteEvent event) {

    }
}

