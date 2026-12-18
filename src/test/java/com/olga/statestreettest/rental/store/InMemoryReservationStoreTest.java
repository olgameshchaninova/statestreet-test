package com.olga.statestreettest.rental.store;

import static org.assertj.core.api.Assertions.assertThat;

import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InMemoryReservationStoreTest extends ReservationStoreContract {

    @Override
    ReservationStore newStore() {
        return new InMemoryReservationStore();
    }

    @Test
    @DisplayName("finds a long booking that started well before the window")
    void findsLongBookingStartedLongBefore() {
        Reservation longBooking = stored(10, 10 + Reservation.MAX_DAYS);

        LocalDateTime windowStart = day(10 + Reservation.MAX_DAYS - 1);
        assertThat(store.findOverlapping(windowStart, windowStart.plusDays(1))).containsExactly(longBooking);
    }

    @Test
    @DisplayName("keeps several bookings that start at the same moment, and removes them one by one")
    void sameStart() {
        Reservation first = stored(3, 5);
        Reservation second = stored(3, 4);

        assertThat(store.findOverlapping(day(3), day(4))).containsExactlyInAnyOrder(first, second);

        assertThat(store.remove(first.id())).isTrue();
        assertThat(store.findOverlapping(day(3), day(4))).containsExactly(second);
    }
}
