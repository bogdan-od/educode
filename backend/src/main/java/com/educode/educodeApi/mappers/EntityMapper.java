package com.educode.educodeApi.mappers;

import java.util.*;
import java.util.stream.Collectors;

public interface EntityMapper<E, D> {
    D toDto(E entity);

    E toEntity(D dto);

    void updateFromDto(D dto, E entity);

    default List<D> toDtoList(Collection<E> entities) {
        return entities == null ? Collections.emptyList()
                : entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    default Set<D> toDtoSet(Collection<E> entities) {
        return entities == null ? Collections.emptySet()
                : entities.stream().map(this::toDto).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    default List<E> toEntityList(Collection<D> dtos) {
        return dtos == null ? Collections.emptyList()
                : dtos.stream().map(this::toEntity).collect(Collectors.toList());
    }

    default Optional<D> toDtoOptional(Optional<E> maybe) {
        return maybe == null ? Optional.empty() : maybe.map(this::toDto);
    }
}
