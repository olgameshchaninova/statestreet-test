package com.olga.statestreettest.rental.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.olga.statestreettest.rental.config.RentalConfig;
import com.olga.statestreettest.rental.exception.CarNotAvailableException;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Fleet;
import com.olga.statestreettest.rental.model.Reservation;
import com.olga.statestreettest.rental.store.InMemoryReservationStore;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RentalScenarioTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 1, 9, 0);

    private static LocalDateTime march(int day, int hour) {
        return LocalDateTime.of(2027, 3, day, hour, 0);
    }

    @Test
    @DisplayName("a weekend at a branch with 2 SUVs: book, fill up, get turned away, cancel, book again")
    void weekendAtTheBranch() {
        Fleet fleet = new Fleet(Map.of(CarType.SEDAN, 3, CarType.SUV, 2, CarType.VAN, 1));
        Clock clock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        CarRentalService branch = new CarRentalService(clock, RentalConfig.inventories(fleet, type -> new InMemoryReservationStore()));

        LocalDateTime friday10 = march(5, 10);
        assertThat(friday10.getDayOfWeek()).isEqualTo(DayOfWeek.FRIDAY);

        Reservation anna = branch.reserve(CarType.SUV, friday10, 3);
        assertThat(anna.end()).isEqualTo(march(8, 10));

        Reservation ben = branch.reserve(CarType.SUV, march(6, 9), 3);

        assertThat(branch.availableCars(CarType.SUV, march(6, 12), 2)).isZero();

        assertThatThrownBy(() -> branch.reserve(CarType.SUV, march(6, 12), 2))
                .isInstanceOf(CarNotAvailableException.class);

        assertThat(branch.availableCars(CarType.SEDAN, march(6, 12), 2)).isEqualTo(3);

        assertThat(branch.cancel(anna.id())).isTrue();
        Reservation chloe = branch.reserve(CarType.SUV, march(6, 12), 2);
        assertThat(chloe.end()).isEqualTo(march(8, 12));

        assertThatThrownBy(() -> branch.reserve(CarType.SUV, march(8, 10), 1))
                .isInstanceOf(CarNotAvailableException.class);

        Reservation dan = branch.reserve(CarType.SUV, ben.end(), 1);
        assertThat(dan.start()).isEqualTo(march(9, 9));

        assertThat(branch.availableCars(CarType.SUV, march(6, 9), 4)).isZero();
    }
}
