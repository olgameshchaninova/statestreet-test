package com.olga.statestreettest.rental.config;

import com.olga.statestreettest.rental.model.CarType;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("rental")
public record RentalProperties(Map<CarType, Integer> fleet, ZoneId zone) {

    public RentalProperties {
        fleet = fleet == null ? Map.of() : Map.copyOf(fleet);
        if (zone == null) {
            throw new IllegalArgumentException("rental.zone must be set to the rental location's time zone");
        }
    }
}
