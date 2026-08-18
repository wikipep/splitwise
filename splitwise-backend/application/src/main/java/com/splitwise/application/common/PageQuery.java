package com.splitwise.application.common;

public record PageQuery(int limit, String cursor) {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;

    public PageQuery {
        limit = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
    }

    public static PageQuery first() {
        return new PageQuery(DEFAULT_LIMIT, null);
    }
}
