package com.splitwise.adapter.rest.dto;

import com.splitwise.application.common.Page;

import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(List<T> items, String nextCursor) {

    public static <S, T> PageResponse<T> from(Page<S> page, Function<S, T> mapper) {
        return new PageResponse<>(page.items().stream().map(mapper).toList(), page.nextCursor());
    }
}
