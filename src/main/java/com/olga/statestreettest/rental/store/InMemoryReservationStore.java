package com.olga.statestreettest.rental.store;

import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

public final class InMemoryReservationStore implements ReservationStore {

    private final NavigableMap<LocalDateTime, Map<UUID, Reservation>> byStart = new TreeMap<>();
    private final Map<UUID, Reservation> byId = new HashMap<>();

    @Override
    public synchronized <T> T withLock(Supplier<T> work) {
        return work.get();
    }

    @Override
    public synchronized void add(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation");
        if (byId.putIfAbsent(reservation.id(), reservation) != null) {
            throw new IllegalArgumentException("reservation " + reservation.id() + " is already stored");
        }
        byStart.computeIfAbsent(reservation.start(), start -> new LinkedHashMap<>())
                .put(reservation.id(), reservation);
    }

    @Override
    public synchronized boolean remove(UUID id) {
        Reservation removed = byId.remove(id);
        if (removed == null) {
            return false;
        }
        Map<UUID, Reservation> sameStart = byStart.get(removed.start());
        sameStart.remove(id);
        if (sameStart.isEmpty()) {
            byStart.remove(removed.start());
        }
        return true;
    }

    @Override
    public synchronized Optional<Reservation> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public synchronized List<Reservation> findOverlapping(LocalDateTime from, LocalDateTime to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("from must be before to: " + from + " / " + to);
        }
        LocalDateTime earliestRelevantStart = from.minusDays(Reservation.MAX_DAYS);
        return byStart.subMap(earliestRelevantStart, true, to, false).values().stream()
                .flatMap(sameStart -> sameStart.values().stream())
                .filter(reservation -> reservation.overlaps(from, to))
                .toList();
    }
}
