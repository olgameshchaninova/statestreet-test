package com.olga.statestreettest.rental.availability;

import com.olga.statestreettest.rental.model.Reservation;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

final class AvailabilityCalculator {

    private AvailabilityCalculator() {
    }

    private record Event(LocalDateTime time, int delta) {
    }

    private static final Comparator<Event> TIME_THEN_ENDS_FIRST =
            Comparator.comparing(Event::time).thenComparingInt(Event::delta);

    public static int peakUsage(Collection<Reservation> bookings, LocalDateTime from, LocalDateTime to) {
        Objects.requireNonNull(bookings, "bookings");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("from must be before to: " + from + " / " + to);
        }

        List<Event> events = new ArrayList<>();
        for (Reservation booking : bookings) {
            if (booking.overlaps(from, to)) {
                events.add(new Event(booking.start(), +1));
                events.add(new Event(booking.end(), -1));
            }
        }
        events.sort(TIME_THEN_ENDS_FIRST);

        int inUse = 0;
        int peak = 0;
        for (Event event : events) {
            inUse += event.delta();
            peak = Math.max(peak, inUse);
        }
        return peak;
    }
}
