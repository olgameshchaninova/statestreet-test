package com.olga.statestreettest.rental.store;

import com.olga.statestreettest.rental.model.CarType;
import com.olga.statestreettest.rental.model.Reservation;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

public final class JdbcReservationStore implements ReservationStore {

    private final CarType carType;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;

    public JdbcReservationStore(CarType carType, JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        this.carType = Objects.requireNonNull(carType, "carType");
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Override
    public <T> T withLock(Supplier<T> work) {
        return transaction.execute(status -> {
            jdbc.sql("SELECT car_type FROM car_type_lock WHERE car_type = :type FOR UPDATE")
                    .param("type", carType.name())
                    .query(String.class)
                    .single();
            return work.get();
        });
    }

    @Override
    public void add(Reservation reservation) {
        try {
            jdbc.sql("""
                            INSERT INTO reservation (id, car_type, start_time, end_time, days)
                            VALUES (:id, :type, :start, :end, :days)""")
                    .param("id", reservation.id())
                    .param("type", carType.name())
                    .param("start", reservation.start())
                    .param("end", reservation.end())
                    .param("days", reservation.days())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("reservation " + reservation.id() + " is already stored", e);
        }
    }

    @Override
    public boolean remove(UUID id) {
        return jdbc.sql("DELETE FROM reservation WHERE id = :id AND car_type = :type")
                .param("id", id)
                .param("type", carType.name())
                .update() > 0;
    }

    @Override
    public Optional<Reservation> findById(UUID id) {
        return jdbc.sql("SELECT id, start_time, days FROM reservation WHERE id = :id AND car_type = :type")
                .param("id", id)
                .param("type", carType.name())
                .query(this::toReservation)
                .optional();
    }

    @Override
    public List<Reservation> findOverlapping(LocalDateTime from, LocalDateTime to) {
        return jdbc.sql("""
                        SELECT id, start_time, days FROM reservation
                        WHERE car_type = :type AND start_time < :to AND end_time > :from""")
                .param("type", carType.name())
                .param("from", from)
                .param("to", to)
                .query(this::toReservation)
                .list();
    }

    private Reservation toReservation(ResultSet row, int rowNumber) throws SQLException {
        return new Reservation(
                row.getObject("id", UUID.class),
                carType,
                row.getObject("start_time", LocalDateTime.class),
                row.getInt("days"));
    }
}
