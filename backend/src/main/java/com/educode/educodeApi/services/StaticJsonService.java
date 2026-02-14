package com.educode.educodeApi.services;

import com.educode.educodeApi.interfaces.StaticJsonProvider;
import org.springframework.stereotype.Service;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

@Service
public class StaticJsonService {

    private final List<StaticJsonProvider> providers;

    public StaticJsonService(List<StaticJsonProvider> providers) {
        this.providers = providers;
    }

    public StaticJsonProvider.CachedJson load(String name) throws IOException {
        return providers.stream()
                .filter(p -> p.supports(name))
                .findFirst()
                .orElseThrow(() ->
                        new FileNotFoundException("No JSON provider for " + name))
                .get(name);
    }
}

