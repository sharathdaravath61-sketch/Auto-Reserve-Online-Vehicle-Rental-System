package com.autoreserve;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/** Reservation engine: availability, booking and cancellation. */
public class BookingService {
    private static final String AVAILABLE = """
            SELECT * FROM vehicle v WHERE v.active = 1 AND NOT EXISTS (
                SELECT 1 FROM booking b
                WHERE b.vehicle_id = v.id AND b.status = 'CONFIRMED'
                  AND b.start <= ? AND b.end >= ?)
            ORDER BY v.id""";

    private final Database database;

    public BookingService(Database database) {
        this.database = database;
    }

    /** Validate the two dates and return the number of rental days. */
    public static int countDays(String start, String end) {
        LocalDate first;
        LocalDate last;
        try {
            first = LocalDate.parse(start);
            last = LocalDate.parse(end);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Please enter valid dates");
        }
        if (first.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Start date is in the past");
        }
        if (last.isBefore(first)) {
            throw new IllegalArgumentException(
                    "End date is before start date");
        }
        return (int) ChronoUnit.DAYS.between(first, last) + 1;
    }

    /** Vehicles with no confirmed booking between start and end. */
    public List<Map<String, Object>> available(String start, String end)
            throws SQLException {
        return database.query(AVAILABLE, end, start);
    }

    /** Book a vehicle. The check and the insert are one transaction. */
    public String reserve(int userId, int vehicleId, String start,
            String end) throws SQLException {
        int days = countDays(start, end);
        try (Connection db = database.connect();
             Statement s = db.createStatement()) {
            s.execute("BEGIN IMMEDIATE"); // lock before checking
            boolean done = false;
            try {
                Map<String, Object> vehicle =
                        Database.query(db, AVAILABLE, end, start).stream()
                        .filter(v -> (int) v.get("id") == vehicleId)
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Vehicle not available for these dates"));
                int amount = days * (int) vehicle.get("rate");
                try (PreparedStatement p = Database.prepare(db,
                        "INSERT INTO booking(user_id, vehicle_id, start, "
                        + "end, amount) VALUES(?, ?, ?, ?, ?)",
                        userId, vehicleId, start, end, amount)) {
                    p.executeUpdate();
                }
                Object number = Database.query(db,
                        "SELECT last_insert_rowid() AS id").get(0).get("id");
                s.execute("COMMIT");
                done = true;
                return "Booking #" + number + " confirmed. Amount: Rs "
                        + amount;
            } finally {
                if (!done) {
                    s.execute("ROLLBACK");
                }
            }
        }
    }

    /** A customer may cancel only their own confirmed booking. */
    public void cancel(int bookingId, int userId) throws SQLException {
        int changed = database.update(
                "UPDATE booking SET status = 'CANCELLED' "
                + "WHERE id = ? AND user_id = ? AND status = 'CONFIRMED'",
                bookingId, userId);
        if (changed == 0) {
            throw new IllegalArgumentException("Booking not found");
        }
    }
}
