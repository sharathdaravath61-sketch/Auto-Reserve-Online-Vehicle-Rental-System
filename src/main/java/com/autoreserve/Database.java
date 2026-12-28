package com.autoreserve;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Database layer of Auto Reserve (SQLite through JDBC). */
public class Database {
    private static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS user(
            id INTEGER PRIMARY KEY,
            name TEXT NOT NULL,
            email TEXT NOT NULL UNIQUE,
            password_hash TEXT NOT NULL,
            role TEXT NOT NULL DEFAULT 'customer')""",
        """
        CREATE TABLE IF NOT EXISTS vehicle(
            id INTEGER PRIMARY KEY,
            name TEXT NOT NULL,
            type TEXT NOT NULL,
            rate INTEGER NOT NULL CHECK(rate > 0),
            active INTEGER NOT NULL DEFAULT 1)""",
        """
        CREATE TABLE IF NOT EXISTS booking(
            id INTEGER PRIMARY KEY,
            user_id INTEGER NOT NULL REFERENCES user(id),
            vehicle_id INTEGER NOT NULL REFERENCES vehicle(id),
            start TEXT NOT NULL,
            end TEXT NOT NULL,
            amount INTEGER NOT NULL,
            status TEXT NOT NULL DEFAULT 'CONFIRMED')"""
    };

    private final String url;

    public Database(String path) {
        this.url = "jdbc:sqlite:" + path;
    }

    public Connection connect() throws SQLException {
        Connection db = DriverManager.getConnection(url);
        try (Statement s = db.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");
            s.execute("PRAGMA busy_timeout = 10000");
        }
        return db;
    }

    /** Create tables, sample vehicles and the administrator account. */
    public void init(String adminEmail, String adminPassword)
            throws SQLException {
        try (Connection db = connect(); Statement s = db.createStatement()) {
            for (String table : SCHEMA) {
                s.execute(table);
            }
            if (query("SELECT 1 FROM vehicle").isEmpty()) {
                addVehicle("Maruti Swift", "Car", 1500);
                addVehicle("Hyundai Creta", "Car", 2800);
                addVehicle("Honda Activa", "Scooter", 400);
                addVehicle("Royal Enfield Classic", "Bike", 900);
            }
            if (query("SELECT 1 FROM user WHERE role = 'admin'").isEmpty()) {
                update("INSERT INTO user(name, email, password_hash, role) "
                        + "VALUES(?, ?, ?, 'admin')", "Administrator",
                        adminEmail, PasswordUtil.hash(adminPassword));
            }
        }
    }

    public void addVehicle(String name, String type, int rate)
            throws SQLException {
        update("INSERT INTO vehicle(name, type, rate) VALUES(?, ?, ?)",
                name, type, rate);
    }

    /** Run INSERT or UPDATE with parameters; returns rows changed. */
    public int update(String sql, Object... values) throws SQLException {
        try (Connection db = connect();
             PreparedStatement p = prepare(db, sql, values)) {
            return p.executeUpdate();
        }
    }

    /** Run SELECT with parameters; each row is a column-to-value map. */
    public List<Map<String, Object>> query(String sql, Object... values)
            throws SQLException {
        try (Connection db = connect()) {
            return query(db, sql, values);
        }
    }

    static List<Map<String, Object>> query(Connection db, String sql,
            Object... values) throws SQLException {
        try (PreparedStatement p = prepare(db, sql, values);
             ResultSet rs = p.executeQuery()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            int columns = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columns; i++) {
                    row.put(rs.getMetaData().getColumnLabel(i),
                            rs.getObject(i));
                }
                rows.add(row);
            }
            return rows;
        }
    }

    static PreparedStatement prepare(Connection db, String sql,
            Object... values) throws SQLException {
        PreparedStatement p = db.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) {
            p.setObject(i + 1, values[i]);
        }
        return p;
    }
}
