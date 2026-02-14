package com.educode.educodeApi.utils;

import com.educode.educodeApi.enums.LogLevel;
import org.slf4j.Marker;

import java.util.*;
import java.util.function.Supplier;


/**
 * Lightweight descriptor of how to log an event. Keeps only suppliers / templates
 * so the thrown exception stays serializable/testable and free of logger API.
 */
public record LogDescriptor(
        LogLevel level,
        String messageTemplate,
        List<Supplier<?>> args,
        Map<String, Supplier<?>> keyValues,
        Marker marker,
        Throwable cause,
        Boolean enabled
) {
    public static LogDescriptor of(LogLevel level, String messageTemplate, List<Supplier<?>> args) {
        return new LogDescriptor(level, messageTemplate, args == null ? List.of() : List.copyOf(args), Map.of(), null, null, true);
    }

    public static LogDescriptor of(LogLevel level, String messageTemplate) {
        return of(level, messageTemplate, null);
    }

    public static LogDescriptor disabled() {
        return new LogDescriptor(null, null, null, null, null, null, false);
    }

    public static Builder builder() { return new Builder(); }


    public static final class Builder {
        private LogLevel level = LogLevel.ERROR;
        private String messageTemplate = "";
        private final List<Supplier<?>> args = new ArrayList<>();
        private final Map<String, Supplier<?>> keyValues = new HashMap<>();
        private Marker marker;
        private Throwable cause;


        public Builder level(LogLevel level) { this.level = Objects.requireNonNull(level); return this; }
        public Builder messageTemplate(String template) { this.messageTemplate = template == null ? "" : template; return this; }
        public Builder arg(Supplier<?> supplier) { this.args.add(supplier); return this; }
        public Builder arg(Object value) { this.args.add(() -> value); return this; }
        public Builder kv(String key, Supplier<?> valueSupplier) { this.keyValues.put(key, valueSupplier); return this; }
        public Builder kv(String key, Object value) { this.keyValues.put(key, () -> value); return this; }
        public Builder marker(Marker m) { this.marker = m; return this; }
        public Builder cause(Throwable t) { this.cause = t; return this; }


        public LogDescriptor build() {
            return new LogDescriptor(level, messageTemplate, List.copyOf(args), Map.copyOf(keyValues), marker, cause, true);
        }
    }
}
