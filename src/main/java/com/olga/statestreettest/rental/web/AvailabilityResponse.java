package com.olga.statestreettest.rental.web;

import com.olga.statestreettest.rental.model.CarType;
import java.time.LocalDateTime;

public record AvailabilityResponse(CarType carType, LocalDateTime start, int days, int availableCars) {
}
