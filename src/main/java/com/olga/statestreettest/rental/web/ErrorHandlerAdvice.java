package com.olga.statestreettest.rental.web;

import com.olga.statestreettest.rental.exception.CarNotAvailableException;
import com.olga.statestreettest.rental.exception.InvalidReservationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ErrorHandlerAdvice extends ResponseEntityExceptionHandler {

    @ExceptionHandler(InvalidReservationException.class)
    ProblemDetail invalidReservation(InvalidReservationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(CarNotAvailableException.class)
    ProblemDetail carNotAvailable(CarNotAvailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(TransientDataAccessException.class)
    ProblemDetail lockTimeout(TransientDataAccessException e) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "too many bookings for this car type right now, please try again");
    }
}
