package com.educode.educodeApi;

import com.educode.educodeApi.utils.StringCollector;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StringCollectorTest {
    @Test
    void testTruncateOutput_Success_KeepsBeginningAndEnd() throws Exception {
        int half = 32 * 1024;
        String beginning = "a".repeat(half);
        String end = "b".repeat(half - 4) + "last";
        var collector = new StringCollector();

        collector.handle(new ByteArrayInputStream((beginning + "x".repeat(half + 1) + end).getBytes(UTF_8)));

        assertEquals(beginning + "\n[output truncated]\n" + end, collector.getResult());
    }
}
