package com.educode.educodeApi.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class CheckerLogCollector {
    private static final int MAX_LOG_SIZE = 50 * 1024;
    private static final int MAX_LINE_LENGTH = 500;
    private static final int MAX_LOG_LINES = 10_000;
    private static final String ELLIPSIS = "...";
    private static final int MAX_LINES_IN_MEMORY = 100;
    private static final int ROTATION_BUFFER_LINES = 20;
    private static final Logger log = LoggerFactory.getLogger(CheckerLogCollector.class);

    private final ReentrantLock fileLock = new ReentrantLock();

    public LogCollection startLogCollection(String checkerId, Path pipePath, Path logFilePath) throws IOException {
        Process reader = new ProcessBuilder("cat", "--", pipePath.toAbsolutePath().toString())
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        CompletableFuture<Void> completion = new CompletableFuture<>();
        Thread.startVirtualThread(() -> {
            try {
                collectLogsWithLimits(checkerId, reader.getInputStream(), logFilePath);
                completion.complete(null);
            } catch (RuntimeException e) {
                completion.completeExceptionally(e);
            }
        });
        return new LogCollection(reader, completion);
    }

    public static final class LogCollection implements AutoCloseable {
        private static final long DRAIN_TIMEOUT_MILLIS = 500;
        private static final long STOP_TIMEOUT_MILLIS = 1000;
        private final Process reader;
        private final CompletableFuture<Void> completion;

        private LogCollection(Process reader, CompletableFuture<Void> completion) {
            this.reader = reader;
            this.completion = completion;
        }

        @Override
        public void close() {
            try {
                try {
                    completion.get(DRAIN_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
                } catch (TimeoutException ignored) {
                    reader.destroyForcibly();
                    completion.get(STOP_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
                }
                if (reader.isAlive()) {
                    reader.destroyForcibly();
                    if (!reader.waitFor(STOP_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)) {
                        log.warn("Checker log reader did not terminate: {}", reader.pid());
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException | TimeoutException e) {
                log.warn("Checker log collection did not finish normally", e);
            } finally {
                if (reader.isAlive()) {
                    reader.destroyForcibly();
                }
            }
        }
    }

    private void collectLogsWithLimits(String checkerId, InputStream input, Path logFilePath) {

        List<String> memoryBuffer = new ArrayList<>();
        int linesProcessed = 0;
        int invalidLines = 0;
        int truncatedLines = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;

            while (linesProcessed < MAX_LOG_LINES && (line = readBoundedLine(reader)) != null) {
                linesProcessed++;
                if (line.length() > MAX_LINE_LENGTH) {
                    line = line.substring(0, MAX_LINE_LENGTH - ELLIPSIS.length()) + ELLIPSIS;
                    truncatedLines++;
                }

                if (isValidLogLine(line)) {
                    String formattedLine = formatLogLine(line);
                    memoryBuffer.add(formattedLine);
                    log.trace("Added valid log line to buffer for checker {}: {}", checkerId, formattedLine);

                    if (memoryBuffer.size() >= MAX_LINES_IN_MEMORY) {
                        log.debug("Memory buffer full ({} lines), flushing to file for checker {}",
                                MAX_LINES_IN_MEMORY, checkerId);
                        flushToFile(checkerId, logFilePath, memoryBuffer);
                        memoryBuffer.clear();
                    }
                } else {
                    invalidLines++;
                    log.debug("Rejected invalid log line for checker {}: {}", checkerId, line);
                }
            }

            if (!memoryBuffer.isEmpty()) {
                log.debug("Flushing remaining {} log lines to file for checker {}",
                        memoryBuffer.size(), checkerId);
                flushToFile(checkerId, logFilePath, memoryBuffer);
                memoryBuffer.clear();
            }

            log.info("Log collection completed for checker {}: {} lines processed, {} invalid, {} truncated",
                    checkerId, linesProcessed, invalidLines, truncatedLines);

        } catch (IOException e) {
            log.debug("Pipe closed for checker {} (expected when checker finishes): {}", checkerId, e.getMessage());
        } finally {
            if (!memoryBuffer.isEmpty()) {
                try {
                    log.warn("Final flush needed for checker {} with {} remaining lines",
                            checkerId, memoryBuffer.size());
                    flushToFile(checkerId, logFilePath, memoryBuffer);
                } catch (Exception e) {
                    log.error("Failed to flush final logs for checker {}", checkerId, e);
                }
            }
        }
    }

    private void flushToFile(String checkerId, Path logFilePath, List<String> newLines) {
        log.debug("Acquiring file lock for checker {} to flush {} lines", checkerId, newLines.size());
        long startTime = System.currentTimeMillis();

        fileLock.lock();
        try {
            log.trace("File lock acquired for checker {} after {}ms", checkerId, System.currentTimeMillis() - startTime);

            Files.createDirectories(logFilePath.getParent());
            log.trace("Created log directory: {}", logFilePath.getParent());

            List<String> existingLines = readExistingLines(logFilePath);
            log.debug("Read {} existing lines from log file for checker {}", existingLines.size(), checkerId);

            existingLines.addAll(newLines);

            long totalSize = calculateTotalSize(existingLines);
            log.debug("Total log size for checker {}: {} bytes (limit: {})", checkerId, totalSize, MAX_LOG_SIZE);

            if (totalSize > MAX_LOG_SIZE) {
                int oldSize = existingLines.size();
                existingLines = rotateLines(existingLines);
                log.info("Rotated log for checker {}: {} -> {} lines (size was {} bytes)",
                        checkerId, oldSize, existingLines.size(), totalSize);
            }

            // Атомарний запис через тимчасовий файл
            writeAtomically(logFilePath, existingLines);
            log.debug("Successfully wrote {} lines to log file for checker {}", existingLines.size(), checkerId);

        } catch (IOException e) {
            log.error("Failed to write logs for checker {} to file {}", checkerId, logFilePath, e);
        } finally {
            fileLock.unlock();
            log.trace("File lock released for checker {}", checkerId);
        }
    }

    private String readBoundedLine(BufferedReader reader) throws IOException {
        StringBuilder prefix = new StringBuilder(MAX_LINE_LENGTH + 1);
        int next;
        while ((next = reader.read()) != -1 && next != '\n' && next != '\r') {
            if (prefix.length() <= MAX_LINE_LENGTH) {
                prefix.append((char) next);
            }
        }
        if (next == '\r') {
            reader.mark(1);
            if (reader.read() != '\n') {
                reader.reset();
            }
        }
        return next == -1 && prefix.isEmpty() ? null : prefix.toString();
    }

    private List<String> readExistingLines(Path logFilePath) {
        if (!Files.isRegularFile(logFilePath, LinkOption.NOFOLLOW_LINKS)) {
            return new ArrayList<>();
        }
        try (var input = Files.newInputStream(logFilePath, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(MAX_LOG_SIZE + 1);
            if (bytes.length <= MAX_LOG_SIZE) {
                return new ArrayList<>(new String(bytes, StandardCharsets.UTF_8).lines().toList());
            }
            log.warn("Existing log file {} exceeds the log size limit; starting fresh", logFilePath);
        } catch (IOException e) {
            log.warn("Failed to read existing log file {}, starting fresh: {}", logFilePath, e.getMessage());
        }
        return new ArrayList<>();
    }

    private long calculateTotalSize(List<String> lines) {
        return lines.stream()
                .mapToLong(line -> line.getBytes(StandardCharsets.UTF_8).length + 1)
                .sum();
    }

    private List<String> rotateLines(List<String> lines) {
        log.debug("Starting log rotation: {} total lines", lines.size());

        if (lines.size() <= ROTATION_BUFFER_LINES) {
            log.debug("No rotation needed: {} lines <= buffer size {}", lines.size(), ROTATION_BUFFER_LINES);
            return lines;
        }

        int removedLines = lines.size() - ROTATION_BUFFER_LINES;
        List<String> rotated = new ArrayList<>(lines.subList(lines.size() - ROTATION_BUFFER_LINES, lines.size()));

        String rotationMarker = String.format("[%s] INFO: Log rotated, %d older entries removed",
                DateTimeFormatter.ISO_INSTANT.format(Instant.now()), removedLines);
        rotated.add(0, rotationMarker);

        log.info("Log rotation completed: removed {} lines, kept {} lines + rotation marker",
                removedLines, ROTATION_BUFFER_LINES);

        return rotated;
    }

    private void writeAtomically(Path logFilePath, List<String> lines) throws IOException {
        Path tempFile = logFilePath.resolveSibling(logFilePath.getFileName() + ".tmp");
        log.trace("Writing {} lines atomically to temp file: {}", lines.size(), tempFile);

        try {
            long startTime = System.currentTimeMillis();

            Files.write(tempFile, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);

            long writeTime = System.currentTimeMillis() - startTime;
            log.trace("Temp file written in {}ms, size: {} bytes", writeTime, Files.size(tempFile));

            Files.move(tempFile, logFilePath, StandardCopyOption.REPLACE_EXISTING);
            log.trace("Atomic move completed: {} -> {}", tempFile, logFilePath);

        } catch (IOException e) {
            log.error("Failed to write atomically to {}", logFilePath, e);

            try {
                if (Files.exists(tempFile)) {
                    Files.delete(tempFile);
                    log.debug("Cleaned up temp file after error: {}", tempFile);
                }
            } catch (IOException cleanupError) {
                log.warn("Failed to cleanup temp file {}", tempFile, cleanupError);
            }
            throw e;
        }
    }

    private String formatLogLine(String line) {
        return String.format("[%s] %s",
                DateTimeFormatter.ISO_INSTANT.format(Instant.now()),
                line);
    }

    private boolean isValidLogLine(String line) {
        if (line == null || line.isEmpty()) {
            log.trace("Rejected null or empty log line");
            return false;
        }

        boolean valid = line.length() <= MAX_LINE_LENGTH &&
                !line.contains("\0") &&  // null bytes
                !line.contains("\r") &&  // carriage return
                !containsDangerousControlChars(line) &&
                !containsSuspiciousPatterns(line);

        if (!valid) {
            log.trace("Rejected invalid log line (length: {}, contains nulls: {}, suspicious patterns: {}): {}",
                    line.length(),
                    line.contains("\0"),
                    containsSuspiciousPatterns(line),
                    line.length() > 100 ? line.substring(0, 100) + "..." : line);
        }

        return valid;
    }

    private boolean containsDangerousControlChars(String line) {
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c < 32 && c != 9 && c != 10) {
                log.debug("Found dangerous control character: {} (code: {}) in line", c, (int)c);
                return true;
            }
        }
        return false;
    }

    private boolean containsSuspiciousPatterns(String line) {
        String lower = line.toLowerCase();
        boolean suspicious = line.contains("\033") ||        // ANSI escape sequences
                lower.contains("javascript:") ||      // JS injection
                lower.contains("<script") ||          // HTML script injection
                lower.contains("data:text/html") ||   // data URI attacks
                lower.contains("%3cscript") ||        // URL encoded script
                lower.contains("\\x00") ||            // null byte attempts
                lower.contains("${") ||               // template injection attempts
                (lower.contains("\\x") && lower.matches(".*\\\\x[0-9a-f]{2}.*")); // hex escapes

        if (suspicious) {
            log.debug("Detected suspicious patterns in log line: {}",
                    line.length() > 100 ? line.substring(0, 100) + "..." : line);
        }

        return suspicious;
    }
}
