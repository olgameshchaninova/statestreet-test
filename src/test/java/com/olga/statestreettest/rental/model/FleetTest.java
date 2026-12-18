package com.olga.statestreettest.rental.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FleetTest {

    @Test
    @DisplayName("there are 3 types of car: Sedan, SUV and Van")
    void threeCarTypes() {
        assertThat(CarType.values()).containsExactly(CarType.SEDAN, CarType.SUV, CarType.VAN);
    }

    @Test
    @DisplayName("the number of cars of each type is limited, and each type has its own limit")
    void holdsSeparateLimitPerType() {
        Fleet fleet = new Fleet(Map.of(CarType.SEDAN, 2, CarType.SUV, 1, CarType.VAN, 3));

        assertThat(fleet.capacityOf(CarType.SEDAN)).isEqualTo(2);
        assertThat(fleet.capacityOf(CarType.SUV)).isEqualTo(1);
        assertThat(fleet.capacityOf(CarType.VAN)).isEqualTo(3);
    }

    @Test
    @DisplayName("rejects a fleet that leaves out a type")
    void rejectsMissingType() {
        assertThatThrownBy(() -> new Fleet(Map.of(CarType.SEDAN, 2, CarType.SUV, 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("VAN");
    }

    @Test
    @DisplayName("rejects a negative count")
    void rejectsNegativeCount() {
        assertThatThrownBy(() -> new Fleet(Map.of(CarType.SEDAN, 2, CarType.SUV, -1, CarType.VAN, 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SUV");
    }

    @Test
    @DisplayName("can't be changed after it is created")
    void isImmutable() {
        Map<CarType, Integer> sizes = new HashMap<>(Map.of(CarType.SEDAN, 2, CarType.SUV, 1, CarType.VAN, 3));
        Fleet fleet = new Fleet(sizes);

        sizes.put(CarType.SEDAN, 99);

        assertThat(fleet.capacityOf(CarType.SEDAN)).isEqualTo(2);
        assertThatThrownBy(() -> fleet.capacity().put(CarType.SEDAN, 99))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
