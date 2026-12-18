package com.olga.statestreettest.rental.store;

import com.olga.statestreettest.rental.model.CarType;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.support.JdbcTransactionManager;

public final class TestDatabase {

    private final DriverManagerDataSource dataSource;

    public TestDatabase() {
        this(10_000);
    }

    TestDatabase(int lockTimeoutMillis) {
        dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=" + lockTimeoutMillis);
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(dataSource);
    }

    public ReservationStore store(CarType type) {
        return new JdbcReservationStore(type, JdbcClient.create(dataSource), new JdbcTransactionManager(dataSource));
    }
}
