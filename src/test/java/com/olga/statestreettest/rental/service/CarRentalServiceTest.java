package com.olga.statestreettest.rental.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.olga.statestreettest.rental.availability.Inventory;
import com.olga.statestreettest.rental.config.RentalConfig;
import com.olga.statestreettest.rental.exception.CarNotAvailableException;
import com.olga.statestreettest.rental.exception.InvalidReservationException;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Fleet;
import com.olga.statestreettest.rental.model.Reservation;
import com.olga.statestreettest.rental.store.InMemoryReservationStore;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CarRentalServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 1, 9, 0);
    private static final Clock CLOCK = clockAt(NOW);

    private static Clock clockAt(LocalDateTime time) {
        return Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    private static LocalDateTime day(int n) {
        return NOW.plusDays(n);
    }

    private static CarRentalService service(int sedans, int suvs, int vans) {
        Fleet fleet = new Fleet(Map.of(CarType.SEDAN, sedans, CarType.SUV, suvs, CarType.VAN, vans));
        return new CarRentalService(CLOCK, RentalConfig.inventories(fleet, type -> new InMemoryReservationStore()));
    }

    private static Map<CarType, Inventory> inventories(int capacityEach) {
        Map<CarType, Inventory> inventories = new EnumMap<>(CarType.class);
        for (CarType type : CarType.values()) {
            inventories.put(type, new Inventory(type, capacityEach, new InMemoryReservationStore()));
        }
        return inventories;
    }

    private static Reservation suv(CarRentalService service, int fromDay, int toDay) {
        return service.reserve(CarType.SUV, day(fromDay), toDay - fromDay);
    }

    private static void assertSuvNotAvailable(CarRentalService service, int fromDay, int toDay) {
        assertThatThrownBy(() -> suv(service, fromDay, toDay)).isInstanceOf(CarNotAvailableException.class);
    }

    @Nested
    @DisplayName("Requirement: reserve a car of a given type at a desired date and time for a given number of days")
    class ReserveByTypeDateTimeAndDays {

        @ParameterizedTest(name = "{0}")
        @EnumSource(CarType.class)
        @DisplayName("each of the 3 types can be reserved; the reservation has the requested type, start and end")
        void reservesEachType(CarType type) {
            CarRentalService service = service(1, 1, 1);
            LocalDateTime start = LocalDateTime.of(2027, 4, 10, 14, 30);

            Reservation reservation = service.reserve(type, start, 3);

            assertThat(reservation.id()).isNotNull();
            assertThat(reservation.carType()).isEqualTo(type);
            assertThat(reservation.start()).isEqualTo(start);
            assertThat(reservation.end()).isEqualTo(LocalDateTime.of(2027, 4, 13, 14, 30));
            assertThat(service.availableCars(type, start, 3)).isZero();
        }

        @Test
        @DisplayName("the time of day matters: a booking starting an hour before another ends still conflicts")
        void timeOfDayMatters() {
            CarRentalService service = service(1, 1, 1);
            suv(service, 1, 3);

            assertThatThrownBy(() -> service.reserve(CarType.SUV, day(3).minusHours(1), 2))
                    .isInstanceOf(CarNotAvailableException.class);
            assertThat(service.reserve(CarType.SUV, day(3), 2)).isNotNull();
        }
    }

    @Nested
    @DisplayName("Requirement: the number of cars of each type is limited")
    class LimitedCarsPerType {

        @Test
        @DisplayName("each type accepts exactly its own capacity; one more fails; a full type doesn't block the others")
        void perTypeLimitsAreIndependent() {
            CarRentalService service = service(2, 1, 3);

            suv(service, 1, 4);
            assertSuvNotAvailable(service, 1, 4);

            for (int i = 0; i < 2; i++) {
                service.reserve(CarType.SEDAN, day(1), 3);
            }
            for (int i = 0; i < 3; i++) {
                service.reserve(CarType.VAN, day(1), 3);
            }
            assertThatThrownBy(() -> service.reserve(CarType.SEDAN, day(1), 3))
                    .isInstanceOf(CarNotAvailableException.class);
            assertThatThrownBy(() -> service.reserve(CarType.VAN, day(1), 3))
                    .isInstanceOf(CarNotAvailableException.class);
        }

        @Test
        @DisplayName("a type with zero cars can't be reserved")
        void zeroCars() {
            CarRentalService service = service(1, 0, 1);

            assertSuvNotAvailable(service, 1, 2);
        }

        @Test
        @DisplayName("back-to-back bookings (one ends as the next starts) reuse the same car")
        void backToBack() {
            CarRentalService service = service(1, 1, 1);

            suv(service, 3, 5);
            suv(service, 5, 7);
            suv(service, 1, 3);

            assertThat(service.availableCars(CarType.SUV, day(1), 6)).isZero();
        }

        @Test
        @DisplayName("bookings that overlap the start or the end of the request count toward the limit")
        void partialOverlapCounts() {
            CarRentalService service = service(1, 1, 1);
            suv(service, 3, 6);

            assertSuvNotAvailable(service, 1, 4);
            assertSuvNotAvailable(service, 5, 8);
            assertSuvNotAvailable(service, 4, 5);
            assertSuvNotAvailable(service, 2, 7);
        }

        @Test
        @DisplayName("peak, not count: two bookings that overlap the request but not each other use only one car")
        void peakNotCount() {
            CarRentalService service = service(1, 2, 1);
            suv(service, 1, 3);
            suv(service, 5, 7);

            Reservation request = suv(service, 2, 6);

            assertThat(request).isNotNull();
            assertSuvNotAvailable(service, 2, 3);
        }

        @Test
        @DisplayName("fragmentation example: with 2 SUVs, R4 [3,5) fits after R1 [1,3), R2 [2,4), R3 [4,6)")
        void fragmentationExample() {
            CarRentalService service = service(1, 2, 1);
            suv(service, 1, 3);
            suv(service, 2, 4);
            suv(service, 4, 6);

            assertThat(service.availableCars(CarType.SUV, day(3), 2)).isEqualTo(1);
            assertThat(suv(service, 3, 5)).isNotNull();
            assertSuvNotAvailable(service, 3, 5);
        }
    }

    @Nested
    @DisplayName("availableCars")
    class AvailableCars {

        @Test
        @DisplayName("is the full capacity when nothing is booked, goes down with bookings and back up after a cancel")
        void tracksBookings() {
            CarRentalService service = service(1, 3, 1);
            assertThat(service.availableCars(CarType.SUV, day(1), 2)).isEqualTo(3);

            Reservation first = suv(service, 1, 3);
            suv(service, 2, 4);
            assertThat(service.availableCars(CarType.SUV, day(1), 2)).isEqualTo(1);

            service.cancel(first.id());
            assertThat(service.availableCars(CarType.SUV, day(1), 2)).isEqualTo(2);
        }

        @Test
        @DisplayName("rejects the same bad input as reserve")
        void validatesLikeReserve() {
            CarRentalService service = service(1, 1, 1);

            assertThatThrownBy(() -> service.availableCars(null, day(1), 1))
                    .isInstanceOf(InvalidReservationException.class);
            assertThatThrownBy(() -> service.availableCars(CarType.SUV, null, 1))
                    .isInstanceOf(InvalidReservationException.class);
            assertThatThrownBy(() -> service.availableCars(CarType.SUV, day(1), 0))
                    .isInstanceOf(InvalidReservationException.class);
            assertThatThrownBy(() -> service.availableCars(CarType.SUV, NOW.minusMinutes(1), 1))
                    .isInstanceOf(InvalidReservationException.class);
        }
    }

    @Nested
    @DisplayName("cancel")
    class Cancel {

        @Test
        @DisplayName("an unknown id, or cancelling twice, returns false")
        void unknownOrRepeated() {
            CarRentalService service = service(1, 1, 1);
            Reservation booking = suv(service, 1, 3);

            assertThat(service.cancel(UUID.randomUUID())).isFalse();
            assertThat(service.cancel(booking.id())).isTrue();
            assertThat(service.cancel(booking.id())).isFalse();
        }

        @Test
        @DisplayName("a booking that has started can't be cancelled (that is a return)")
        void startedBooking() {
            Map<CarType, Inventory> inventories = inventories(1);
            CarRentalService today = new CarRentalService(CLOCK, inventories);
            Reservation startsNow = today.reserve(CarType.SUV, NOW, 2);
            Reservation startsLater = today.reserve(CarType.VAN, day(1), 2);

            assertThatThrownBy(() -> today.cancel(startsNow.id())).isInstanceOf(InvalidReservationException.class);

            CarRentalService later = new CarRentalService(clockAt(day(2)), inventories);
            assertThatThrownBy(() -> later.cancel(startsLater.id())).isInstanceOf(InvalidReservationException.class);
            assertThat(later.availableCars(CarType.VAN, day(2), 1)).isZero();
        }

        @Test
        @DisplayName("rejects a missing id")
        void nullId() {
            assertThatThrownBy(() -> service(1, 1, 1).cancel(null)).isInstanceOf(InvalidReservationException.class);
        }
    }

    @Nested
    @DisplayName("validation")
    class Validation {

        private final CarRentalService service = service(1, 1, 1);

        @Test
        @DisplayName("a start in the past is rejected")
        void pastStart() {
            assertThatThrownBy(() -> service.reserve(CarType.SUV, NOW.minusMinutes(1), 1))
                    .isInstanceOf(InvalidReservationException.class)
                    .hasMessageContaining("past");
        }

        @Test
        @DisplayName("a start of exactly now is accepted")
        void startNow() {
            assertThat(service.reserve(CarType.SUV, NOW, 1).start()).isEqualTo(NOW);
        }
    }

    @Nested
    @DisplayName("wiring")
    class Wiring {

        @Test
        @DisplayName("the service needs an inventory for every type")
        void missingType() {
            Map<CarType, Inventory> inventories = inventories(1);
            inventories.remove(CarType.VAN);

            assertThatThrownBy(() -> new CarRentalService(CLOCK, inventories))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("VAN");
        }

        @Test
        @DisplayName("each inventory must be stored under its own type")
        void mismatchedKey() {
            Map<CarType, Inventory> inventories = inventories(1);
            inventories.put(CarType.VAN, inventories.get(CarType.SUV));

            assertThatThrownBy(() -> new CarRentalService(CLOCK, inventories))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("an inventory rejects a reservation of another type")
        void inventoryRejectsOtherType() {
            Inventory suvs = new Inventory(CarType.SUV, 1, new InMemoryReservationStore());
            Reservation sedan = new Reservation(UUID.randomUUID(), CarType.SEDAN, day(1), 1);

            assertThatThrownBy(() -> suvs.tryReserve(sedan)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
