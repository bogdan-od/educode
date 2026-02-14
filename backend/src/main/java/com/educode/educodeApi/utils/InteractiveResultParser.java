package com.educode.educodeApi.utils;

import com.educode.educodeApi.DTO.code.InteractiveResult;
import com.educode.educodeApi.exceptions.InteractiveParseFloatException;
import com.educode.educodeApi.exceptions.InteractiveScoreFileDoesNotExistsException;
import com.educode.educodeApi.exceptions.InteractiveScoreReadingException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class InteractiveResultParser {
    private InteractiveResultParser() {}

    public static InteractiveResult parse(Path resultPath) {
        String stringScore, message = "";
        double score;

        if (!Files.exists(resultPath.resolve("score")))
            throw new InteractiveScoreFileDoesNotExistsException("File %s does not exists".formatted(resultPath.resolve("score").toString()));

        try {
            stringScore = Files.readString(resultPath.resolve("score"));
        } catch (IOException e) {
            throw new InteractiveScoreReadingException("Error while reading score", e);
        }

        try {
            message = Files.readString(resultPath.resolve("message"));
        } catch (IOException ignored) {}

        try {
            score = Float.parseFloat(stringScore);
        } catch (NumberFormatException | NullPointerException e) {
            throw new InteractiveParseFloatException("Error parsing float", e, stringScore);
        }

        return new InteractiveResult(score, message);
    }
}
