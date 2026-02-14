package com.educode.educodeApi.utils;

import com.educode.educodeApi.interfaces.ResultingStreamHandler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

public class StringCollector implements ResultingStreamHandler {
    private final StringBuilder output = new StringBuilder();

    @Override
    public void handle(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }
    }

    @Override
    public String getResult() {
        return output.toString();
    }
}
