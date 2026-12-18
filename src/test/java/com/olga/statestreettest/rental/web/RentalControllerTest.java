package com.olga.statestreettest.rental.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.olga.statestreettest.rental.config.RentalConfig;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Fleet;
import com.olga.statestreettest.rental.model.Reservation;
import com.olga.statestreettest.rental.service.CarRentalService;
import com.olga.statestreettest.rental.store.InMemoryReservationStore;
import com.olga.statestreettest.rental.store.ReservationStore;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class RentalControllerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 1, 9, 0);
    private static final LocalDateTime START = LocalDateTime.of(2027, 3, 5, 10, 0);
    private static final String SUV_FOR_3_DAYS = """
            {"carType": "SUV", "start": "2027-03-05T10:00:00", "days": 3}""";

    private final CarRentalService service = serviceWith(type -> new InMemoryReservationStore());
    private final MockMvc mvc = mvcFor(service);

    private static CarRentalService serviceWith(Function<CarType, ReservationStore> stores) {
        Fleet fleet = new Fleet(Map.of(CarType.SEDAN, 1, CarType.SUV, 1, CarType.VAN, 1));
        Clock clock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new CarRentalService(clock, RentalConfig.inventories(fleet, stores));
    }

    private static MockMvc mvcFor(CarRentalService service) {
        return MockMvcBuilders.standaloneSetup(new RentalController(service))
                .setControllerAdvice(new ErrorHandlerAdvice())
                .build();
    }

    private ResultActions postReservation(String body) throws Exception {
        return mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @DisplayName("POST a reservation: 201 with the booking, and the car is taken")
    void reserves() throws Exception {
        postReservation(SUV_FOR_3_DAYS)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.carType").value("SUV"))
                .andExpect(jsonPath("$.start").value("2027-03-05T10:00:00"))
                .andExpect(jsonPath("$.end").value("2027-03-08T10:00:00"))
                .andExpect(jsonPath("$.days").value(3));

        assertThat(service.availableCars(CarType.SUV, START, 3)).isZero();
    }

    @Test
    @DisplayName("POST when every car is taken: 409 with the reason")
    void noCarLeft() throws Exception {
        service.reserve(CarType.SUV, START, 3);

        postReservation(SUV_FOR_3_DAYS)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value(containsString("no SUV is free")));
    }

    @ParameterizedTest
    @DisplayName("POST with invalid input: 400")
    @ValueSource(strings = {
        "{\"carType\": \"SUV\", \"start\": \"2027-03-05T10:00:00\", \"days\": 0}",
        "{\"start\": \"2027-03-05T10:00:00\", \"days\": 3}",
        "{\"carType\": \"TRUCK\", \"start\": \"2027-03-05T10:00:00\", \"days\": 3}"
    })
    void invalidInput(String body) throws Exception {
        postReservation(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    @DisplayName("DELETE a reservation: 204, then 404 because it is gone")
    void cancels() throws Exception {
        Reservation booking = service.reserve(CarType.SUV, START, 3);

        mvc.perform(delete("/api/reservations/{id}", booking.id())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/reservations/{id}", booking.id())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE with an unknown id: 404; with a malformed id: 400")
    void cancelUnknownOrMalformed() throws Exception {
        mvc.perform(delete("/api/reservations/{id}", UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/reservations/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("waiting too long for the lock: 503, so the client knows to retry")
    void lockTimeout() throws Exception {
        ReservationStore busy = mock(ReservationStore.class);
        when(busy.withLock(any())).thenThrow(new QueryTimeoutException("lock timeout"));

        mvcFor(serviceWith(type -> busy))
                .perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(SUV_FOR_3_DAYS))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(containsString("try again")));
    }

    @Test
    @DisplayName("GET availability: the number of free cars; a missing parameter is a 400")
    void availability() throws Exception {
        mvc.perform(get("/api/availability").param("carType", "SUV").param("start", "2027-03-05T10:00").param("days", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCars").value(1));

        mvc.perform(get("/api/availability").param("carType", "SUV")).andExpect(status().isBadRequest());
    }
}
