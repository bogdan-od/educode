package com.educode.educodeApi.services;

import com.educode.educodeApi.lazyinit.LazyInclude;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class LazyInitializerService {
    public <T> void initialize(T entity, Set<? extends LazyInclude<T>> includes) {
        if (entity == null || includes == null || includes.isEmpty())
            return;

        includes.forEach(i -> i.initialize(entity));
    }
    public <T> void initializeAll(Iterable<T> list, Set<? extends LazyInclude<T>> includes) {
        list.forEach(entity -> initialize(entity, includes));
    }
}