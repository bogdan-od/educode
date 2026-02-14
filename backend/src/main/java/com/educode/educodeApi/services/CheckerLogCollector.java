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
import java.util.concurrent.locks.ReentrantLock;

@Service
public class CheckerLogCollector {
    private static final int MAX_LOG_SIZE = 50 * 1024; // 50KB на checker
    private static final int MAX_LINE_LENGTH = 500;
    private static final int MAX_LINES_IN_MEMORY = 100; // защита от RAM
    private static final int ROTATION_BUFFER_LINES = 20; // сколько оставляем при ротации
    private static final Logger log = LoggerFactory.getLogger(CheckerLogCollector.class);

    private final ReentrantLock fileLock = new ReentrantLock();

    public void startLogCollection(String checkerId, Path pipePath, Path logFilePath) {
        CompletableFuture.runAsync(() -> {
            try {
                collectLogsWithLimits(checkerId, pipePath, logFilePath);
            } catch (Exception e) {
                log.warn("Log collection failed for checker {}: {}", checkerId, e.getMessage());
            }
        });
    }

    private void collectLogsWithLimits(String checkerId, Path pipePath, Path logFilePath) {
        log.info("Starting log collection for checker {} from pipe {}", checkerId, pipePath);

        List<String> memoryBuffer = new ArrayList<>();
        int linesProcessed = 0;
        int invalidLines = 0;
        int truncatedLines = 0;

        try (BufferedReader reader = Files.newBufferedReader(pipePath, StandardCharsets.UTF_8)) {
            log.debug("Successfully opened pipe for reading: {}", pipePath);
            String line;

            while ((line = reader.readLine()) != null && linesProcessed < 10000) { // защита от бесконечного цикла
                linesProcessed++;
                log.trace("Read line #{} from pipe: {}", linesProcessed, line);

                // Защита от длинных строк
                if (line.length() > MAX_LINE_LENGTH) {
                    log.debug("Truncating long line for checker {} (length: {} -> {})",
                            checkerId, line.length(), MAX_LINE_LENGTH);
                    line = line.substring(0, MAX_LINE_LENGTH - 3) + "...";
                    truncatedLines++;
                }

                // Валидация содержимого
                if (isValidLogLine(line)) {
                    String formattedLine = formatLogLine(line);
                    memoryBuffer.add(formattedLine);
                    log.trace("Added valid log line to buffer for checker {}: {}", checkerId, formattedLine);

                    // Защита от переполнения памяти - записываем батчами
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

            // Записываем оставшиеся логи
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
            // Финальная запись, если что-то осталось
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

            // Создаем директорию если не существует
            Files.createDirectories(logFilePath.getParent());
            log.trace("Created log directory: {}", logFilePath.getParent());

            List<String> existingLines = readExistingLines(logFilePath);
            log.debug("Read {} existing lines from log file for checker {}", existingLines.size(), checkerId);

            existingLines.addAll(newLines);

            // Проверяем размер и ротируем если нужно
            long totalSize = calculateTotalSize(existingLines);
            log.debug("Total log size for checker {}: {} bytes (limit: {})", checkerId, totalSize, MAX_LOG_SIZE);

            if (totalSize > MAX_LOG_SIZE) {
                int oldSize = existingLines.size();
                existingLines = rotateLines(existingLines);
                log.info("Rotated log for checker {}: {} -> {} lines (size was {} bytes)",
                        checkerId, oldSize, existingLines.size(), totalSize);
            }

            // Атомарная запись через временный файл
            writeAtomically(logFilePath, existingLines);
            log.debug("Successfully wrote {} lines to log file for checker {}", existingLines.size(), checkerId);

        } catch (IOException e) {
            log.error("Failed to write logs for checker {} to file {}", checkerId, logFilePath, e);
        } finally {
            fileLock.unlock();
            log.trace("File lock released for checker {}", checkerId);
        }
    }

    private List<String> readExistingLines(Path logFilePath) throws IOException {
        List<String> lines = new ArrayList<>();
        if (Files.exists(logFilePath)) {
            try {
                long fileSize = Files.size(logFilePath);
                log.trace("Reading existing log file {} (size: {} bytes)", logFilePath, fileSize);

                lines = Files.readAllLines(logFilePath, StandardCharsets.UTF_8);
                log.trace("Successfully read {} lines from existing log file", lines.size());
            } catch (IOException e) {
                log.warn("Failed to read existing log file {}, starting fresh: {}", logFilePath, e.getMessage());
            }
        } else {
            log.trace("Log file {} does not exist, starting fresh", logFilePath);
        }
        return lines;
    }

    private long calculateTotalSize(List<String> lines) {
        return lines.stream()
                .mapToLong(line -> line.getBytes(StandardCharsets.UTF_8).length + 1) // +1 для \n
                .sum();
    }

    private List<String> rotateLines(List<String> lines) {
        log.debug("Starting log rotation: {} total lines", lines.size());

        // Оставляем только последние ROTATION_BUFFER_LINES строк
        if (lines.size() <= ROTATION_BUFFER_LINES) {
            log.debug("No rotation needed: {} lines <= buffer size {}", lines.size(), ROTATION_BUFFER_LINES);
            return lines;
        }

        int removedLines = lines.size() - ROTATION_BUFFER_LINES;
        List<String> rotated = new ArrayList<>(lines.subList(lines.size() - ROTATION_BUFFER_LINES, lines.size()));

        // Добавляем маркер ротации
        String rotationMarker = String.format("[%s] INFO: Log rotated, %d older entries removed",
                DateTimeFormatter.ISO_INSTANT.format(Instant.now()), removedLines);
        rotated.add(0, rotationMarker);

        log.info("Log rotation completed: removed {} lines, kept {} lines + rotation marker",
                removedLines, ROTATION_BUFFER_LINES);

        return rotated;
    }

    private void writeAtomically(Path logFilePath, List<String> lines) throws IOException {
        // Временный файл в той же директории
        Path tempFile = logFilePath.resolveSibling(logFilePath.getFileName() + ".tmp");
        log.trace("Writing {} lines atomically to temp file: {}", lines.size(), tempFile);

        try {
            long startTime = System.currentTimeMillis();

            // Записываем во временный файл
            Files.write(tempFile, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);

            long writeTime = System.currentTimeMillis() - startTime;
            log.trace("Temp file written in {}ms, size: {} bytes", writeTime, Files.size(tempFile));

            // Атомарное переименование
            Files.move(tempFile, logFilePath, StandardCopyOption.REPLACE_EXISTING);
            log.trace("Atomic move completed: {} -> {}", tempFile, logFilePath);

        } catch (IOException e) {
            log.error("Failed to write atomically to {}", logFilePath, e);

            // Убираем временный файл в случае ошибки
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

        // Базовые проверки безопасности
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
        // Проверяем только действительно опасные control символы
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            // Разрешаем: tab(9), newline(10), пробел(32+)
            // Запрещаем: 0-8, 11-31 (опасные control символы)
            if (c < 32 && c != 9 && c != 10) {
                log.debug("Found dangerous control character: {} (code: {}) in line", c, (int)c);
                return true;
            }
        }
        return false;
    }

    private boolean containsSuspiciousPatterns(String line) {
        // Защита только от реально опасных паттернов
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
