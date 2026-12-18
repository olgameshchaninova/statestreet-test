package com.olga.statestreettest.rental.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.TransientDataAccessException;

class JdbcReservationStoreTest extends ReservationStoreContract {

    private static final LocalDateTime START = LocalDateTime.of(2027, 3, 5, 10, 0);

    @Override
    ReservationStore newStore() {
        return new TestDatabase().store(CarType.SEDAN);
    }

    @Test
    @DisplayName("stores of different car types share the table but don't see each other's bookings")
    void typesAreSeparate() {
        TestDatabase database = new TestDatabase();
        Reservation suv = new Reservation(UUID.randomUUID(), CarType.SUV, START, 3);
        database.store(CarType.SUV).add(suv);
        ReservationStore vans = database.store(CarType.VAN);

        assertThat(vans.findOverlapping(START, START.plusDays(3))).isEmpty();
        assertThat(vans.findById(suv.id())).isEmpty();
        assertThat(vans.remove(suv.id())).isFalse();
        assertThat(database.store(CarType.SUV).findById(suv.id())).contains(suv);
    }

    @Test
    @DisplayName("while one type is locked, the same type has to wait (here until the timeout) and other types don't")
    void locksOnlyItsOwnType() {
        TestDatabase database = new TestDatabase(100);
        ReservationStore suvs = database.store(CarType.SUV);
        ReservationStore suvsElsewhere = database.store(CarType.SUV);
        ReservationStore vans = database.store(CarType.VAN);

        suvs.withLock(() -> {
            assertThatThrownBy(() -> onAnotherThread(suvsElsewhere))
                    .hasCauseInstanceOf(TransientDataAccessException.class);
            assertThat(onAnotherThread(vans)).isEqualTo("got the lock");
            return null;
        });
        assertThat(onAnotherThread(suvsElsewhere)).isEqualTo("got the lock");
    }

    private static String onAnotherThread(ReservationStore store) {
        return CompletableFuture.supplyAsync(() -> store.withLock(() -> "got the lock")).join();
    }

    @Test
    @DisplayName("if the work fails, nothing it saved is kept")
    void rollsBack() {
        ReservationStore store = newStore();
        Reservation booking = new Reservation(UUID.randomUUID(), CarType.SEDAN, START, 3);

        assertThatThrownBy(() -> store.withLock(() -> {
            store.add(booking);
            throw new IllegalStateException("fails after saving");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(store.findById(booking.id())).isEmpty();
    }
}
