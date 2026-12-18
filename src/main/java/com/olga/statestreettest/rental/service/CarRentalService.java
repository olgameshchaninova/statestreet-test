package com.olga.statestreettest.rental.service;

import com.olga.statestreettest.rental.availability.Inventory;
import com.olga.statestreettest.rental.exception.CarNotAvailableException;
import com.olga.statestreettest.rental.exception.InvalidReservationException;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class CarRentalService {

    private final Clock clock;
    private final Map<CarType, Inventory> inventories;

    public CarRentalService(Clock clock, Map<CarType, Inventory> inventories) {
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(inventories, "inventories");
        EnumMap<CarType, Inventory> copy = new EnumMap<>(CarType.class);
        for (CarType type : CarType.values()) {
            Inventory inventory = inventories.get(type);
            if (inventory == null) {
                throw new IllegalArgumentException("no inventory given for " + type);
            }
            if (inventory.carType() != type) {
                throw new IllegalArgumentException(
                        "inventory for " + inventory.carType() + " was given under key " + type);
            }
            copy.put(type, inventory);
        }
        this.inventories = Collections.unmodifiableMap(copy);
    }

    public Reservation reserve(CarType type, LocalDateTime start, int days) {
        Reservation reservation = new Reservation(UUID.randomUUID(), type, start, days);
        requireNotInPast(start);
        if (!inventories.get(type).tryReserve(reservation)) {
            throw new CarNotAvailableException(
                    "no " + type + " is free for the whole of " + start + " to " + reservation.end());
        }
        return reservation;
    }

    public boolean cancel(UUID id) {
        if (id == null) {
            throw new InvalidReservationException("id must not be null");
        }
        for (Inventory inventory : inventories.values()) {
            if (inventory.cancel(id, this::now)) {
                return true;
            }
        }
        return false;
    }

    public int availableCars(CarType type, LocalDateTime start, int days) {
        Reservation candidate = new Reservation(UUID.randomUUID(), type, start, days);
        requireNotInPast(start);
        return inventories.get(type).available(candidate.start(), candidate.end());
    }

    private void requireNotInPast(LocalDateTime start) {
        if (start.isBefore(now())) {
            throw new InvalidReservationException("start " + start + " is in the past");
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
