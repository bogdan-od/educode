package com.educode.educodeApi;

import com.educode.educodeApi.exceptions.InteractiveParseFloatException;
import com.educode.educodeApi.exceptions.InteractiveScoreReadingException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.educode.educodeApi.utils.InteractiveResultParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InteractiveResultParserTest {
    @TempDir
    Path resultPath;

    @Test
    void testReadResult_Success_Normal() throws IOException {
        Files.writeString(resultPath.resolve("score"), "75.5\n");
        Files.writeString(resultPath.resolve("message"), "Частково правильно");

        var score = InteractiveResultParser.parse(resultPath);
        assertEquals(75.5, score.getScore());
        assertEquals("Частково правильно", score.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "NaN", "Infinity", "-Infinity", "1e100", "invalid"})
    void testReadResult_Fail_InvalidScore(String score) throws IOException {
        Files.writeString(resultPath.resolve("score"), score);
        assertThrows(InteractiveParseFloatException.class, () -> InteractiveResultParser.parse(resultPath));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 100, 101})
    void testReadResult_Success_FiniteScore(int score) throws IOException {
        Files.writeString(resultPath.resolve("score"), Integer.toString(score));
        assertEquals((double) score, InteractiveResultParser.parse(resultPath).getScore());
    }

    @Test
    void testReadResult_Fail_OversizedScore() throws IOException {
        Files.writeString(resultPath.resolve("score"), " ".repeat(128) + "1");

        assertThrows(InteractiveScoreReadingException.class, () -> InteractiveResultParser.parse(resultPath));
    }

    @Test
    void testReadResult_Success_IgnoresOversizedMessage() throws IOException {
        Files.writeString(resultPath.resolve("score"), "100");
        Files.writeString(resultPath.resolve("message"), "a".repeat(16 * 1024 + 1));

        var score = InteractiveResultParser.parse(resultPath);
        assertEquals(100, score.getScore());
        assertEquals("", score.getMessage());
    }
}
