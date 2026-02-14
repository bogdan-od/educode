package com.educode.educodeApi.services.base;

import com.educode.educodeApi.lazyinit.LazyInclude;
import com.educode.educodeApi.services.LazyInitializerService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

public interface BaseEntityService<T, ID> {

    JpaRepository<T, ID> getRepository();
    LazyInitializerService getLazyInitializerService();

    @Transactional(readOnly = true)
    default T findById(ID id, Set<? extends LazyInclude<T>> includes) {
        T entity = findById(id);
        if (entity != null && includes != null && !includes.isEmpty()) {
            getLazyInitializerService().initialize(entity, includes);
        }
        return entity;
    }

    default T findById(ID id) {
        return (id == null) ? null : getRepository().findById(id).orElse(null);
    }

    @Transactional(readOnly = true)
    default Page<T> findAll(Pageable pageable, Set<? extends LazyInclude<T>> includes) {
        var entities = getRepository().findAll(pageable);
        getLazyInitializerService().initializeAll(entities, includes);
        return entities;
    }

    @Transactional(readOnly = true)
    default List<T> findAll(Set<? extends LazyInclude<T>> includes) {
        var entities = getRepository().findAll();
        getLazyInitializerService().initializeAll(entities, includes);
        return entities;
    }

    @Transactional(readOnly = true)
    default List<T> findAll() {
        return getRepository().findAll();
    }
}

