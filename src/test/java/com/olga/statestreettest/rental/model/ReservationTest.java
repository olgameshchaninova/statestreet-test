package com.olga.statestreettest.rental.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.olga.statestreettest.rental.exception.InvalidReservationException;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReservationTest {

    private static final LocalDateTime START = LocalDateTime.of(2027, 1, 30, 10, 0);

    private static Reservation reservation(LocalDateTime start, int days) {
        return new Reservation(UUID.randomUUID(), CarType.SUV, start, days);
    }

    @Nested
    @DisplayName("a reservation is for a car type at a chosen date and time for a number of days")
    class Creation {

        @Test
        @DisplayName("ends the given number of days after the start, at the same time of day")
        void endIsStartPlusDays() {
            assertThat(reservation(START, 3).end()).isEqualTo(LocalDateTime.of(2027, 2, 2, 10, 0));
        }

        @ParameterizedTest(name = "days = {0}")
        @ValueSource(ints = {1, Reservation.MAX_DAYS})
        @DisplayName("accepts the shortest and the longest allowed rental")
        void acceptsDaysWithinRange(int days) {
            assertThat(reservation(START, days).days()).isEqualTo(days);
        }
    }

    @Nested
    @DisplayName("an invalid reservation can't be created")
    class Validation {

        @ParameterizedTest(name = "days = {0}")
        @ValueSource(ints = {0, Reservation.MAX_DAYS + 1})
        @DisplayName("rejects a rental length outside 1..MAX_DAYS")
        void rejectsDaysOutOfRange(int days) {
            assertThatThrownBy(() -> reservation(START, days))
                    .isInstanceOf(InvalidReservationException.class)
                    .hasMessageContaining("days");
        }

        @Test
        @DisplayName("rejects a missing id, car type or start")
        void rejectsMissingFields() {
            assertThatThrownBy(() -> new Reservation(null, CarType.SUV, START, 1))
                    .isInstanceOf(InvalidReservationException.class)
                    .hasMessageContaining("id");
            assertThatThrownBy(() -> new Reservation(UUID.randomUUID(), null, START, 1))
                    .isInstanceOf(InvalidReservationException.class)
                    .hasMessageContaining("car type");
            assertThatThrownBy(() -> new Reservation(UUID.randomUUID(), CarType.SUV, null, 1))
                    .isInstanceOf(InvalidReservationException.class)
                    .hasMessageContaining("start");
        }

        @Test
        @DisplayName("rejects a rental that would end beyond the latest date Java can represent")
        void rejectsEndBeyondMaxDate() {
            LocalDateTime lastPossibleStart = LocalDateTime.MAX.minusDays(3);

            assertThat(reservation(lastPossibleStart, 3).end()).isEqualTo(LocalDateTime.MAX);
            assertThatThrownBy(() -> reservation(lastPossibleStart.plusNanos(1), 3))
                    .isInstanceOf(InvalidReservationException.class)
                    .hasMessageContaining("latest supported date");
        }
    }

    @Nested
    @DisplayName("overlap uses [start, end): touching ends don't count")
    class Overlaps {

        private final Reservation booking = reservation(START, 3);
        private final LocalDateTime end = booking.end();

        @Test
        @DisplayName("a window that ends as the booking starts, or starts as it ends, doesn't overlap")
        void touchingWindows() {
            assertThat(booking.overlaps(START.minusDays(2), START)).isFalse();
            assertThat(booking.overlaps(end, end.plusDays(2))).isFalse();
        }

        @Test
        @DisplayName("a window that covers only the first or last minute overlaps")
        void windowTouchingByOneMinute() {
            assertThat(booking.overlaps(START.minusDays(1), START.plusMinutes(1))).isTrue();
            assertThat(booking.overlaps(end.minusMinutes(1), end.plusDays(1))).isTrue();
        }

        @Test
        @DisplayName("an empty or reversed window is a programming error")
        void rejectsEmptyOrReversedWindow() {
            assertThatThrownBy(() -> booking.overlaps(START, START))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> booking.overlaps(end, START))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
