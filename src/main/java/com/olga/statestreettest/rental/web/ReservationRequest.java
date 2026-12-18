package com.olga.statestreettest.rental.web;

import com.olga.statestreettest.rental.model.CarType;
import java.time.LocalDateTime;

public record ReservationRequest(CarType carType, LocalDateTime start, int days) {
}
