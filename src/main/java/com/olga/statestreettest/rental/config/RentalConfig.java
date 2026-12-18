package com.olga.statestreettest.rental.config;

import com.olga.statestreettest.rental.availability.Inventory;
import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Fleet;
import com.olga.statestreettest.rental.service.CarRentalService;
import com.olga.statestreettest.rental.store.JdbcReservationStore;
import com.olga.statestreettest.rental.store.ReservationStore;
import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
@EnableConfigurationProperties(RentalProperties.class)
public class RentalConfig {

    @Bean
    Fleet fleet(RentalProperties properties) {
        return new Fleet(properties.fleet());
    }

    @Bean
    Clock clock(RentalProperties properties) {
        return Clock.system(properties.zone());
    }

    @Bean
    CarRentalService carRentalService(
            Fleet fleet, Clock clock, JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        return new CarRentalService(
                clock, inventories(fleet, type -> new JdbcReservationStore(type, jdbc, transactionManager)));
    }

    public static Map<CarType, Inventory> inventories(Fleet fleet, Function<CarType, ReservationStore> stores) {
        Map<CarType, Inventory> inventories = new EnumMap<>(CarType.class);
        for (CarType type : CarType.values()) {
            inventories.put(type, new Inventory(type, fleet.capacityOf(type), stores.apply(type)));
        }
        return inventories;
    }
}
