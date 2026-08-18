package com.splitwise.domain.group;

import java.util.Objects;
import java.util.UUID;

public record GroupId(UUID value) implements Comparable<GroupId> {

    public GroupId {
        Objects.requireNonNull(value, "value");
    }

    public static GroupId of(UUID value) {
        return new GroupId(value);
    }

    public static GroupId of(String value) {
        return new GroupId(UUID.fromString(value));
    }

    @Override
    public int compareTo(GroupId other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
