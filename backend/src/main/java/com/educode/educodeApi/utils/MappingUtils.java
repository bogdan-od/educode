package com.educode.educodeApi.utils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class MappingUtils {

    private MappingUtils() {}

    public static <E, D> List<D> toDtoList(Collection<E> entities, Function<E, D> mapper) {
        return toDtoCollection(entities, mapper, null, false, Collectors.toList());
    }

    public static <E, D, K extends Comparable<? super K>> List<D> toDtoList(
            Collection<E> entities,
            Function<E, D> mapper,
            Function<D, K> keyExtractor,
            boolean reverse) {
        return toDtoCollection(entities, mapper, keyExtractor, reverse, Collectors.toList());
    }

    public static <E, D, K extends Comparable<? super K>> List<D> toDtoList(
            Collection<E> entities,
            Function<E, D> mapper,
            Function<D, K> keyExtractor) {
        return toDtoList(entities, mapper, keyExtractor, true);
    }

    public static <E, D> Set<D> toDtoSet(Collection<E> entities, Function<E, D> mapper) {
        return toDtoCollection(entities, mapper, null, false, Collectors.toSet());
    }

    public static <E, D> List<D> toDtoListSafe(Collection<E> entities, Function<E, D> mapper) {
        return entities == null ? Collections.emptyList()
                : entities.stream()
                .filter(Objects::nonNull)
                .map(mapper)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    public static <E, D, K extends Comparable<? super K>, C> C toDtoCollection(
            Collection<E> entities,
            Function<E, D> mapper,
            Function<D, K> keyExtractor,
            boolean reverse,
            Collector<? super D, ?, C> collector) {

        Stream<E> src = (entities == null) ? Stream.empty() : entities.stream();

        var stream = src.map(mapper);
        if (keyExtractor != null) {
            Comparator<D> cmp = Comparator.comparing(keyExtractor);
            stream = stream.sorted(reverse ? cmp.reversed() : cmp);
        }
        return stream.collect(collector);
    }
}