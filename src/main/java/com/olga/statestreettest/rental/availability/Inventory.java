package com.olga.statestreettest.rental.availability;

import com.olga.statestreettest.rental.exception.InvalidReservationException;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import com.olga.statestreettest.rental.store.ReservationStore;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class Inventory {

    private final CarType carType;
    private final int capacity;
    private final ReservationStore store;

    public Inventory(CarType carType, int capacity, ReservationStore store) {
        this.carType = Objects.requireNonNull(carType, "carType");
        this.store = Objects.requireNonNull(store, "store");
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must be >= 0, was " + capacity);
        }
        this.capacity = capacity;
    }

    public CarType carType() {
        return carType;
    }

    public int capacity() {
        return capacity;
    }

    public boolean tryReserve(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation");
        if (reservation.carType() != carType) {
            throw new IllegalArgumentException(
                    "a " + reservation.carType() + " reservation can't be stored in the " + carType + " inventory");
        }
        return store.withLock(() -> {
            if (peakUsage(reservation.start(), reservation.end()) >= capacity) {
                return false;
            }
            store.add(reservation);
            return true;
        });
    }

    public boolean cancel(UUID id, Supplier<LocalDateTime> now) {
        Objects.requireNonNull(now, "now");
        return store.withLock(() -> {
            Optional<Reservation> found = store.findById(id);
            if (found.isEmpty()) {
                return false;
            }
            if (!found.get().start().isAfter(now.get())) {
                throw new InvalidReservationException("reservation " + id + " has already started");
            }
            return store.remove(id);
        });
    }

    public int available(LocalDateTime from, LocalDateTime to) {
        return Math.max(0, capacity - peakUsage(from, to));
    }

    private int peakUsage(LocalDateTime from, LocalDateTime to) {
        return AvailabilityCalculator.peakUsage(store.findOverlapping(from, to), from, to);
    }
}
