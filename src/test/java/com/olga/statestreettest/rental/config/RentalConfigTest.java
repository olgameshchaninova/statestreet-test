package com.olga.statestreettest.rental.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Fleet;
import com.olga.statestreettest.rental.service.CarRentalService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

@SpringBootTest
class RentalConfigTest {

    @Autowired
    private RentalProperties properties;

    @Autowired
    private Fleet fleet;

    @Autowired
    private Clock clock;

    @Autowired
    private CarRentalService service;

    @Test
    @DisplayName("fleet sizes and zone are read from application.properties")
    void bindsProperties() {
        assertThat(fleet.capacityOf(CarType.SEDAN)).isEqualTo(3);
        assertThat(fleet.capacityOf(CarType.SUV)).isEqualTo(2);
        assertThat(fleet.capacityOf(CarType.VAN)).isEqualTo(1);
        assertThat(properties.zone()).isEqualTo(ZoneId.of("Europe/Warsaw"));
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Europe/Warsaw"));
    }

    @Test
    @DisplayName("the service is wired with the configured fleet")
    void serviceUsesConfiguredFleet() {
        LocalDateTime start = LocalDateTime.now(clock).plusYears(5);

        assertThat(service.availableCars(CarType.SEDAN, start, 1)).isEqualTo(3);
        assertThat(service.availableCars(CarType.VAN, start, 1)).isEqualTo(1);
    }

    @Test
    @DisplayName("startup fails on a misspelled car type instead of silently ignoring it")
    void failsOnUnknownType() {
        new ApplicationContextRunner()
                .withUserConfiguration(RentalConfig.class)
                .withPropertyValues("rental.fleet.sedans=3", "rental.fleet.suv=2", "rental.fleet.van=1", "rental.zone=UTC")
                .run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("sedans"));
    }

    @Test
    @DisplayName("startup fails with a clear message if the zone is missing")
    void failsOnMissingZone() {
        new ApplicationContextRunner()
                .withUserConfiguration(RentalConfig.class)
                .withPropertyValues("rental.fleet.sedan=3", "rental.fleet.suv=2", "rental.fleet.van=1")
                .run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("rental.zone"));
    }
}
