package com.educode.educodeApi.utils;

import com.educode.educodeApi.interfaces.InputWriter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;

public class StringWriter implements InputWriter {
    private final String input;

    public StringWriter(String input) {
        this.input = input;
    }

    @Override
    public void write(OutputStream stream) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(stream))) {
            writer.write(input);
            writer.flush();
        }
    }
}
