package com.educode.educodeApi.utils;

import java.io.IOException;
import java.io.UncheckedIOException;

public class Unchecked {
    @FunctionalInterface
    public interface IOCallable {
        void call() throws IOException, InterruptedException;
    }

    public static Runnable run(IOCallable callable) {
        return () -> {
            try {
                callable.call();
            } catch (IOException | InterruptedException e) {
                throw new UncheckedIOException(new IOException(e));
            }
        };
    }
}

