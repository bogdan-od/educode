package com.educode.educodeApi.utils;

import com.educode.educodeApi.interfaces.ResultingStreamHandler;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class StringCollector implements ResultingStreamHandler {
    static final int MAX_CAPTURE_BYTES = 64 * 1024;
    private String output = "";

    @Override
    public void handle(InputStream stream) throws IOException {
        try (stream) {
            byte[] prefix = stream.readNBytes(MAX_CAPTURE_BYTES);
            int half = MAX_CAPTURE_BYTES / 2;
            byte[] previous = new byte[half];
            byte[] current = new byte[half];
            int count = stream.readNBytes(current, 0, half);
            if (count == 0) {
                output = new String(prefix, StandardCharsets.UTF_8);
                return;
            }
            System.arraycopy(prefix, half, previous, 0, half);
            while (count == half) {
                byte[] reusable = previous;
                previous = current;
                current = reusable;
                count = stream.readNBytes(current, 0, half);
            }
            byte[] tail = new byte[half];
            System.arraycopy(previous, count, tail, 0, half - count);
            System.arraycopy(current, 0, tail, half - count, count);
            output = new String(prefix, 0, half, StandardCharsets.UTF_8)
                    + "\n[output truncated]\n" + new String(tail, StandardCharsets.UTF_8);
        }
    }

    @Override
    public String getResult() {
        return output;
    }
}
