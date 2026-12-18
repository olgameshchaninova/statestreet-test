package com.olga.statestreettest.rental.availability;

import static org.assertj.core.api.Assertions.assertThat;

import com.olga.statestreettest.rental.exception.CarNotAvailableException;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import com.olga.statestreettest.rental.service.CarRentalService;
import com.olga.statestreettest.rental.store.InMemoryReservationStore;
import com.olga.statestreettest.rental.store.ReservationStore;
import com.olga.statestreettest.rental.store.TestDatabase;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class InventoryConcurrencyTest {

    private static final int THREADS = 50;
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 1, 9, 0);
    private static final LocalDateTime START = NOW.plusDays(1);
    private static final int DAYS = 3;

    private final ExecutorService pool = Executors.newFixedThreadPool(THREADS);

    @AfterEach
    void shutDownPool() throws InterruptedException {
        pool.shutdownNow();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    @DisplayName("50 simultaneous requests for 3 cars: exactly 3 succeed and exactly 3 are stored")
    void onlyCapacityManySucceed() throws Exception {
        SlowStore store = new SlowStore();
        Inventory suvs = new Inventory(CarType.SUV, 3, store);

        List<Boolean> results = runAtOnce(THREADS,
                i -> () -> suvs.tryReserve(new Reservation(UUID.randomUUID(), CarType.SUV, START, DAYS)));

        assertThat(results.stream().filter(booked -> booked).count()).isEqualTo(3);
        assertThat(store.findOverlapping(START, START.plusDays(DAYS))).hasSize(3);
    }

    @Test
    @DisplayName("simultaneous requests across all 3 types: each type ends with exactly its own capacity booked")
    void eachTypeFillsToItsOwnCapacity() throws Exception {
        Map<CarType, Integer> capacity = Map.of(CarType.SEDAN, 2, CarType.SUV, 1, CarType.VAN, 3);
        Map<CarType, Inventory> inventories = new EnumMap<>(CarType.class);
        capacity.forEach((type, count) -> inventories.put(type, new Inventory(type, count, new SlowStore())));
        CarRentalService service = new CarRentalService(
                Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC), inventories);
        CarType[] types = CarType.values();

        List<Optional<CarType>> results = runAtOnce(THREADS, i -> () -> {
            CarType type = types[i % types.length];
            try {
                service.reserve(type, START, DAYS);
                return Optional.of(type);
            } catch (CarNotAvailableException notAvailable) {
                return Optional.empty();
            }
        });

        for (CarType type : types) {
            long booked = results.stream().filter(result -> result.equals(Optional.of(type))).count();
            assertThat(booked).as("bookings of %s", type).isEqualTo(capacity.get(type).longValue());
            assertThat(service.availableCars(type, START, DAYS)).as("cars of %s left", type).isZero();
        }
    }

    @RepeatedTest(5)
    @DisplayName("two servers on one database, 50 simultaneous requests for 3 cars: exactly 3 are booked")
    void databaseLockHoldsAcrossServers() throws Exception {
        TestDatabase database = new TestDatabase();
        Inventory serverA = new Inventory(CarType.SUV, 3, new SlowStore(database.store(CarType.SUV)));
        Inventory serverB = new Inventory(CarType.SUV, 3, new SlowStore(database.store(CarType.SUV)));

        List<Boolean> results = runAtOnce(THREADS, i -> () -> (i % 2 == 0 ? serverA : serverB)
                .tryReserve(new Reservation(UUID.randomUUID(), CarType.SUV, START, DAYS)));

        assertThat(results.stream().filter(booked -> booked).count()).isEqualTo(3);
        assertThat(database.store(CarType.SUV).findOverlapping(START, START.plusDays(DAYS))).hasSize(3);
    }

    private interface TaskFactory<T> {
        Callable<T> create(int index);
    }

    private <T> List<T> runAtOnce(int count, TaskFactory<T> tasks) throws Exception {
        if (count > THREADS) {
            throw new IllegalArgumentException("at most " + THREADS + " tasks, or the latch never opens");
        }
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Callable<T> task = tasks.create(i);
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return task.call();
            }));
        }
        assertThat(ready.await(10, TimeUnit.SECONDS)).as("all threads ready").isTrue();
        go.countDown();

        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        return results;
    }

    private static final class SlowStore implements ReservationStore {

        private static final long PAUSE_MILLIS = 5;

        private final ReservationStore delegate;

        SlowStore() {
            this(new InMemoryReservationStore());
        }

        SlowStore(ReservationStore delegate) {
            this.delegate = delegate;
        }

        @Override
        public <T> T withLock(Supplier<T> work) {
            return delegate.withLock(work);
        }

        @Override
        public void add(Reservation reservation) {
            delegate.add(reservation);
        }

        @Override
        public boolean remove(UUID id) {
            return delegate.remove(id);
        }

        @Override
        public Optional<Reservation> findById(UUID id) {
            return delegate.findById(id);
        }

        @Override
        public List<Reservation> findOverlapping(LocalDateTime from, LocalDateTime to) {
            List<Reservation> found = delegate.findOverlapping(from, to);
            try {
                Thread.sleep(PAUSE_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted", e);
            }
            return found;
        }
    }
}
