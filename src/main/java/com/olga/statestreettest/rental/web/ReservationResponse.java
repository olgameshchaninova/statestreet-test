package com.olga.statestreettest.rental.web;

import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.UUID;

public record ReservationResponse(UUID id, CarType carType, LocalDateTime start, LocalDateTime end, int days) {

    static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.id(), reservation.carType(), reservation.start(), reservation.end(), reservation.days());
    }
}
