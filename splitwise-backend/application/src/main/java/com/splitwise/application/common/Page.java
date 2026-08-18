package com.splitwise.application.common;

import java.util.List;

/**
 * Pagina a cursore. Niente offset: su una lista di spese che cresce in testa, l'offset fa
 * comparire e sparire elementi mentre si scorre.
 */
public record Page<T>(List<T> items, String nextCursor) {

    public Page {
        items = List.copyOf(items);
    }

    public static <T> Page<T> of(List<T> items, String nextCursor) {
        return new Page<>(items, nextCursor);
    }

    public <R> Page<R> map(java.util.function.Function<T, R> mapper) {
        return new Page<>(items.stream().map(mapper).toList(), nextCursor);
    }
}
