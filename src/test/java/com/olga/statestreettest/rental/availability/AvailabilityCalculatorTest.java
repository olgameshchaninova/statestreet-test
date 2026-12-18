package com.olga.statestreettest.rental.availability;

import static org.assertj.core.api.Assertions.assertThat;

import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AvailabilityCalculatorTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2027, 3, 1, 9, 0);

    private static LocalDateTime day(int n) {
        return BASE.plusDays(n);
    }

    private static Reservation booking(int fromDay, int toDay) {
        return new Reservation(UUID.randomUUID(), CarType.SUV, day(fromDay), toDay - fromDay);
    }

    private static int peak(List<Reservation> bookings, int fromDay, int toDay) {
        return AvailabilityCalculator.peakUsage(bookings, day(fromDay), day(toDay));
    }

    @Test
    @DisplayName("back-to-back bookings (one ends as the next starts) reuse one car, in whatever order they are given")
    void chainedBackToBack() {
        assertThat(peak(List.of(booking(4, 6), booking(0, 2), booking(2, 4)), 0, 10)).isEqualTo(1);
    }

    @Test
    @DisplayName("two bookings that partly overlap use two cars")
    void partialOverlap() {
        assertThat(peak(List.of(booking(0, 3), booking(2, 5)), 0, 10)).isEqualTo(2);
    }

    @Test
    @DisplayName("identical bookings each use a car")
    void identical() {
        assertThat(peak(List.of(booking(1, 3), booking(1, 3), booking(1, 3)), 0, 10)).isEqualTo(3);
    }

    @Test
    @DisplayName("peak, not count: two bookings that each overlap the window but not each other use one car")
    void peakNotCount() {
        assertThat(peak(List.of(booking(0, 3), booking(5, 8)), 2, 6)).isEqualTo(1);
    }

    @Test
    @DisplayName("fragmentation example: R1 [0,2), R2 [1,3), R3 [3,5) leave one car free for R4 [2,4)")
    void fragmentationExample() {
        List<Reservation> existing = List.of(booking(0, 2), booking(1, 3), booking(3, 5));

        assertThat(peak(existing, 0, 5)).isEqualTo(2);
        assertThat(peak(existing, 2, 4)).isEqualTo(1);
    }

    @Test
    @DisplayName("bookings that only touch the window, or lie outside it, are ignored")
    void ignoresBookingsOutsideWindow() {
        List<Reservation> bookings = List.of(booking(2, 4), booking(6, 8), booking(0, 1), booking(5, 6));

        assertThat(peak(bookings, 4, 6)).isEqualTo(1);
    }

    @Test
    @DisplayName("overlap outside the window doesn't count")
    void peakOutsideWindowIgnored() {
        assertThat(peak(List.of(booking(0, 6), booking(1, 3)), 4, 8)).isEqualTo(1);
    }
}
