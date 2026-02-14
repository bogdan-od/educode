package com.educode.educodeApi.utils;

import com.educode.educodeApi.interfaces.StaticJsonProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ExternalJsonProvider implements StaticJsonProvider {

    @Value("${staticdata.external.dir}")
    private String dir;

    private final Map<String, CachedJsonWithTs> cache = new ConcurrentHashMap<>();

    @Override
    public boolean supports(String name) {
        return new File(dir, name).exists();
    }

    @Override
    public CachedJson get(String name) throws IOException {
        File file = new File(dir, name);
        long lm = file.lastModified();
        var entry = cache.get(name);

        if (entry != null && entry.lastModified == lm) {
            return entry.cached;
        }

        String json = Files.readString(file.toPath());
        // ETag — просто метка времени
        String etag = "\"" + lm + "\"";
        var newCached = new CachedJson(json, etag);
        cache.put(name, new CachedJsonWithTs(newCached, lm));
        return newCached;
    }

    private static class CachedJsonWithTs {
        final CachedJson cached;
        final long lastModified;
        CachedJsonWithTs(CachedJson c, long ts) {
            this.cached = c;
            this.lastModified = ts;
        }
    }
}

