package com.educode.educodeApi.utils;

import com.educode.educodeApi.DTO.code.InteractiveResult;
import com.educode.educodeApi.exceptions.InteractiveParseFloatException;
import com.educode.educodeApi.exceptions.InteractiveScoreFileDoesNotExistsException;
import com.educode.educodeApi.exceptions.InteractiveScoreReadingException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

public class InteractiveResultParser {
    private static final int MAX_SCORE_BYTES = 128;
    private static final int MAX_MESSAGE_BYTES = 16 * 1024;

    private InteractiveResultParser() {}

    public static InteractiveResult parse(Path resultPath) {
        Path scorePath = resultPath.resolve("score");
        String stringScore;
        try {
            stringScore = readResultFile(scorePath, MAX_SCORE_BYTES);
        } catch (NoSuchFileException e) {
            throw new InteractiveScoreFileDoesNotExistsException("File %s does not exist".formatted(scorePath));
        } catch (IOException e) {
            throw new InteractiveScoreReadingException("Error while reading score", e);
        }

        float score;
        try {
            score = Float.parseFloat(stringScore);
        } catch (NumberFormatException e) {
            throw new InteractiveParseFloatException("Error parsing float", e, stringScore);
        }
        if (!Float.isFinite(score) || score < 0) {
            throw new InteractiveParseFloatException("Checker score must be finite and non-negative", null, stringScore);
        }

        String message = "";
        try {
            message = readResultFile(resultPath.resolve("message"), MAX_MESSAGE_BYTES);
        } catch (IOException ignored) {}

        return new InteractiveResult(score, message);
    }

    private static String readResultFile(Path path, int maxBytes) throws IOException {
        if (Files.notExists(path, NOFOLLOW_LINKS)) {
            throw new NoSuchFileException(path.toString());
        }
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) {
            throw new IOException("Expected a regular result file: " + path);
        }
        try (var input = Files.newInputStream(path, NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(maxBytes + 1);
            if (bytes.length > maxBytes) {
                throw new IOException("Result file exceeds " + maxBytes + " bytes: " + path);
            }
            return UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        }
    }
}
