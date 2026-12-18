package com.olga.statestreettest.rental.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

abstract class ReservationStoreContract {

    private static final LocalDateTime BASE = LocalDateTime.of(2027, 3, 1, 9, 0);

    final ReservationStore store = newStore();

    abstract ReservationStore newStore();

    static LocalDateTime day(int n) {
        return BASE.plusDays(n);
    }

    Reservation stored(int fromDay, int toDay) {
        Reservation reservation = new Reservation(UUID.randomUUID(), CarType.SEDAN, day(fromDay), toDay - fromDay);
        store.add(reservation);
        return reservation;
    }

    @Test
    @DisplayName("finds bookings that overlap the window, including by their first or last part")
    void findsOverlapping() {
        Reservation overlapsStart = stored(8, 11);
        Reservation inside = stored(11, 12);
        Reservation overlapsEnd = stored(14, 20);
        Reservation covers = stored(5, 25);

        assertThat(store.findOverlapping(day(10), day(15)))
                .containsExactlyInAnyOrder(overlapsStart, inside, overlapsEnd, covers);
    }

    @Test
    @DisplayName("skips bookings that only touch the window or lie outside it")
    void skipsBackToBackAndDisjoint() {
        stored(8, 10);
        stored(15, 17);
        stored(1, 3);
        stored(30, 31);

        assertThat(store.findOverlapping(day(10), day(15))).isEmpty();
    }

    @Test
    @DisplayName("finds by id, and removing reports whether there was anything to remove")
    void findAndRemoveById() {
        Reservation reservation = stored(3, 5);

        assertThat(store.findById(reservation.id())).contains(reservation);
        assertThat(store.remove(reservation.id())).isTrue();
        assertThat(store.findById(reservation.id())).isEmpty();
        assertThat(store.remove(reservation.id())).isFalse();
        assertThat(store.findOverlapping(day(0), day(10))).isEmpty();
    }

    @Test
    @DisplayName("rejects storing the same id twice")
    void rejectsDuplicateId() {
        Reservation reservation = stored(3, 5);

        assertThatThrownBy(() -> store.add(reservation)).isInstanceOf(IllegalArgumentException.class);
    }
}
