package com.educode.educodeApi.utils;

import com.educode.educodeApi.interfaces.StaticJsonProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ClasspathJsonProvider implements StaticJsonProvider {

    private final Map<String, CachedJson> cache = new ConcurrentHashMap<>();

    @Override
    public boolean supports(String name) {
        return getClass().getClassLoader().getResource("staticdata/" + name) != null;
    }

    @Override
    public CachedJson get(String name) throws IOException {
        return cache.computeIfAbsent(name, n -> {
            try (InputStream is =
                         getClass().getClassLoader()
                                 .getResourceAsStream("staticdata/" + n)) {
                byte[] bytes = is.readAllBytes();
                String json = new String(bytes, StandardCharsets.UTF_8);
                String etag = "\"" + DigestUtils.md5DigestAsHex(bytes) + "\"";
                return new CachedJson(json, etag);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
