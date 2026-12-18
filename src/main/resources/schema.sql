CREATE TABLE car_type_lock (
    car_type VARCHAR(20) PRIMARY KEY
);

INSERT INTO car_type_lock (car_type) VALUES ('SEDAN'), ('SUV'), ('VAN');

CREATE TABLE reservation (
    id         UUID PRIMARY KEY,
    car_type   VARCHAR(20)  NOT NULL REFERENCES car_type_lock (car_type),
    start_time TIMESTAMP(9) NOT NULL,
    end_time   TIMESTAMP(9) NOT NULL,
    days       INT          NOT NULL
);

CREATE INDEX reservation_type_end ON reservation (car_type, end_time);
