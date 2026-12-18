package com.olga.statestreettest.rental.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public record Fleet(Map<CarType, Integer> capacity) {

    public Fleet {
        Objects.requireNonNull(capacity, "capacity");
        EnumMap<CarType, Integer> copy = new EnumMap<>(CarType.class);
        for (CarType type : CarType.values()) {
            Integer count = capacity.get(type);
            if (count == null) {
                throw new IllegalArgumentException("no capacity given for " + type);
            }
            if (count < 0) {
                throw new IllegalArgumentException(
                        "capacity for " + type + " must be >= 0, was " + count);
            }
            copy.put(type, count);
        }
        capacity = Collections.unmodifiableMap(copy);
    }

    public int capacityOf(CarType type) {
        return capacity.get(Objects.requireNonNull(type, "type"));
    }
}
