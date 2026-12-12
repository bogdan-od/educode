package com.educode.educodeApi;

import com.educode.educodeApi.services.CheckerLogCollector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckerLogCollectorTest {
    @TempDir
    Path directory;

    @Test
    void testTruncateLog_Success_KeepsNextLine() throws Exception {
        Path source = directory.resolve("source.log");
        Path target = directory.resolve("target.log");
        Files.writeString(source, "a".repeat(4096) + "\r\nnext line");

        new CheckerLogCollector().startLogCollection("test", source, target).close();

        var lines = Files.readAllLines(target);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).endsWith("] " + "a".repeat(497) + "..."));
        assertTrue(lines.get(1).endsWith("] next line"));
    }

    @Test
    void testStopFifoReader_Success_NoWriter() throws Exception {
        Path fifo = createFifo();
        ProcessHandle reader;
        try (var collection = new CheckerLogCollector().startLogCollection("test", fifo, directory.resolve("target.log"))) {
            reader = ProcessHandle.current().children()
                    .filter(child -> child.info().arguments().stream()
                            .flatMap(java.util.Arrays::stream).anyMatch(fifo.toString()::equals))
                    .findFirst().orElseThrow();
            assertTrue(reader.isAlive());
            assertTimeout(Duration.ofSeconds(4), collection::close);
            assertFalse(reader.isAlive());
        }
    }

    @Test
    void testCollectLines_Success_FromFifo() throws Exception {
        Path fifo = createFifo();
        Path target = directory.resolve("target.log");
        try (var collection = new CheckerLogCollector().startLogCollection("test", fifo, target)) {
            Process writer = new ProcessBuilder("tee", "--", fifo.toString())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            try {
                try (var input = writer.getOutputStream()) {
                    input.write("checker message\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                assertTrue(writer.waitFor(5, TimeUnit.SECONDS));
                assertEquals(0, writer.exitValue());
            } finally {
                if (writer.isAlive()) {
                    writer.destroyForcibly();
                }
            }
        }
        assertTrue(Files.readAllLines(target).getFirst().endsWith("] checker message"));
    }

    private Path createFifo() throws Exception {
        Path fifo = directory.resolve("checker.log");
        Process mkfifo = new ProcessBuilder("mkfifo", fifo.toString()).start();
        assertTrue(mkfifo.waitFor(5, TimeUnit.SECONDS));
        assertEquals(0, mkfifo.exitValue());
        return fifo;
    }

    @Test
    void testCollectLog_Success_ReplacesOversizedLog() throws Exception {
        Path source = directory.resolve("source.log");
        Path target = directory.resolve("target.log");
        Files.writeString(source, "next line");
        Files.writeString(target, "b".repeat(50 * 1024 + 1));

        new CheckerLogCollector().startLogCollection("test", source, target).close();

        var lines = Files.readAllLines(target);
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().endsWith("] next line"));
    }
}
