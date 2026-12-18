package com.olga.statestreettest.rental.model;

import com.olga.statestreettest.rental.exception.InvalidReservationException;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record Reservation(UUID id, CarType carType, LocalDateTime start, int days) {

    public static final int MAX_DAYS = 365;

    public Reservation {
        if (id == null) {
            throw new InvalidReservationException("id must not be null");
        }
        if (carType == null) {
            throw new InvalidReservationException("car type must not be null");
        }
        if (start == null) {
            throw new InvalidReservationException("start must not be null");
        }
        if (days < 1 || days > MAX_DAYS) {
            throw new InvalidReservationException(
                    "days must be between 1 and " + MAX_DAYS + ", was " + days);
        }
        if (start.isAfter(LocalDateTime.MAX.minusDays(days))) {
            throw new InvalidReservationException(
                    "a " + days + "-day rental starting " + start + " ends beyond the latest supported date");
        }
    }

    public LocalDateTime end() {
        return start.plusDays(days);
    }

    public boolean overlaps(LocalDateTime from, LocalDateTime to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("from must be before to: " + from + " / " + to);
        }
        return start.isBefore(to) && from.isBefore(end());
    }
}
