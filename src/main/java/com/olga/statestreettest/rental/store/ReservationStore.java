package com.olga.statestreettest.rental.store;

import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public interface ReservationStore {

    <T> T withLock(Supplier<T> work);

    void add(Reservation reservation);

    boolean remove(UUID id);

    Optional<Reservation> findById(UUID id);

    List<Reservation> findOverlapping(LocalDateTime from, LocalDateTime to);
}
