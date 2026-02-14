package com.educode.educodeApi.utils;

import com.educode.educodeApi.models.Puzzle;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class StdOptional<T> {
    private static final StdOptional<?> EMPTY = new StdOptional<>();

    private final boolean hasValue;
    private final T value;

    private StdOptional() {
        this.hasValue = false;
        this.value = null;
    }

    private StdOptional(T value) {
        this.hasValue = true;
        this.value = value;
    }

    public static <T> StdOptional<T> empty() {
        @SuppressWarnings("unchecked")
        StdOptional<T> t = (StdOptional<T>) EMPTY;
        return t;
    }

    public static <T> StdOptional<T> of(T value) {
        return new StdOptional<>(value);
    }

    public static <T> StdOptional<T> ofNull() {
        return new StdOptional<>(null);
    }

    public static <T> StdOptional<List<T>> ofEmptyList() {
        return new StdOptional<>(Collections.emptyList());
    }

    public static <T> StdOptional<Set<T>> ofEmptySet() {
        return new StdOptional<>(Collections.emptySet());
    }

    public boolean isEmpty() {
        return !hasValue;
    }

    public boolean hasValue() {
        return hasValue;
    }

    public T getValue() {
        return value;
    }

    public boolean isNull() {
        return hasValue && value == null;
    }

    public T orElse(T defaultValue) {
        return hasValue ? value : defaultValue;
    }

    public T orElseGet(Supplier<T> supplier) {
        return hasValue ? value : supplier.get();
    }
}
