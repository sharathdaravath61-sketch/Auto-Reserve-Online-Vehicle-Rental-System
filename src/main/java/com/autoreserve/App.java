package com.autoreserve;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Auto Reserve - online vehicle rental system (web application). */
public class App {
    private final Database database;
    private final BookingService booking;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public App(String dbPath) throws SQLException {
        database = new Database(dbPath);
        booking = new BookingService(database);
        database.init(env("ADMIN_EMAIL", "admin@autoreserve.local"),
                env("ADMIN_PASSWORD", "admin123"));
    }

    public static void main(String[] args) throws Exception {
        new App("autoreserve.db").start(5000);
        System.out.println("Open http://127.0.0.1:5000 in a browser");
    }

    /** Start the server on this computer only. */
    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", this::handle);
        server.start();
        return server;
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null ? fallback : value;
    }

    // ---------- request handling ----------
    private void handle(HttpExchange x) throws IOException {
        try (x) {
            String path = x.getRequestURI().getPath();
            if (path.equals("/style.css")) {
                try (InputStream css =
                        App.class.getResourceAsStream("/style.css")) {
                    send(x, 200, "text/css", css.readAllBytes());
                }
                return;
            }
            Session s = session(x);
            if (x.getRequestMethod().equals("POST")) {
                Map<String, String> form = parse(new String(
                        x.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8));
                if (!s.csrf.equals(form.get("csrf"))) {
                    error(x, 400, "Bad request");
                } else {
                    post(x, s, path, form);
                }
            } else {
                get(x, s, path);
            }
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            error(x, 500, "Something went wrong");
        }
    }

    private void get(HttpExchange x, Session s, String path)
            throws IOException, SQLException {
        switch (path) {
            case "/" -> home(x, s);
            case "/login" -> html(x, Views.login(s));
            case "/register" -> html(x, Views.register(s));
            case "/bookings" -> {
                if (allowed(x, s, "customer")) {
                    html(x, Views.bookings(s, database.query(
                        "SELECT b.*, v.name AS vehicle FROM booking b "
                        + "JOIN vehicle v ON v.id = b.vehicle_id "
                        + "WHERE b.user_id = ? ORDER BY b.id DESC",
                        s.userId)));
                }
            }
            case "/admin" -> {
                if (allowed(x, s, "admin")) {
                    html(x, Views.admin(s, database.query(
                        "SELECT * FROM vehicle ORDER BY id"), database.query(
                        "SELECT b.*, v.name AS vehicle, u.name AS customer "
                        + "FROM booking b "
                        + "JOIN vehicle v ON v.id = b.vehicle_id "
                        + "JOIN user u ON u.id = b.user_id "
                        + "ORDER BY b.id DESC")));
                }
            }
            default -> error(x, 404, "Page not found");
        }
    }

    private void post(HttpExchange x, Session s, String path,
            Map<String, String> form) throws IOException, SQLException {
        if (path.equals("/register")) {
            register(x, s, form);
        } else if (path.equals("/login")) {
            login(x, s, form);
        } else if (path.equals("/logout")) {
            sessions.values().remove(s);
            redirect(x, "/");
        } else if (path.matches("/book/\\d{1,9}")) {
            if (allowed(x, s, "customer")) {
                try {
                    s.message = booking.reserve(s.userId, id(path),
                            form.getOrDefault("start", ""),
                            form.getOrDefault("end", ""));
                    redirect(x, "/bookings");
                } catch (IllegalArgumentException e) {
                    s.message = e.getMessage();
                    redirect(x, "/");
                }
            }
        } else if (path.matches("/cancel/\\d{1,9}")) {
            if (allowed(x, s, "customer")) {
                try {
                    booking.cancel(id(path), s.userId);
                    s.message = "Booking cancelled";
                } catch (IllegalArgumentException e) {
                    s.message = e.getMessage();
                }
                redirect(x, "/bookings");
            }
        } else if (path.equals("/admin/add")) {
            if (allowed(x, s, "admin")) {
                addVehicle(x, s, form);
            }
        } else if (path.matches("/admin/toggle/\\d{1,9}")) {
            if (allowed(x, s, "admin")) {
                database.update("UPDATE vehicle SET active = 1 - active "
                        + "WHERE id = ?", id(path));
                redirect(x, "/admin");
            }
        } else {
            error(x, 404, "Page not found");
        }
    }

    // ---------- account pages ----------
    private void register(HttpExchange x, Session s,
            Map<String, String> form) throws IOException, SQLException {
        String name = form.getOrDefault("name", "").strip();
        String email = form.getOrDefault("email", "").strip().toLowerCase();
        String password = form.getOrDefault("password", "");
        if (name.isEmpty() || !email.contains("@") || password.length() < 6) {
            s.message = "Enter a name, valid email and 6+ char password";
        } else if (!database.query("SELECT 1 FROM user WHERE email = ?",
                email).isEmpty()) {
            s.message = "This email is already registered";
        } else {
            database.update("INSERT INTO user(name, email, password_hash) "
                    + "VALUES(?, ?, ?)", name, email,
                    PasswordUtil.hash(password));
            s.message = "Registration successful. Please log in";
            redirect(x, "/login");
            return;
        }
        html(x, Views.register(s));
    }

    private void login(HttpExchange x, Session s, Map<String, String> form)
            throws IOException, SQLException {
        List<Map<String, Object>> users = database.query(
                "SELECT * FROM user WHERE email = ?",
                form.getOrDefault("email", "").strip().toLowerCase());
        if (users.isEmpty() || !PasswordUtil.matches(
                form.getOrDefault("password", ""),
                (String) users.get(0).get("password_hash"))) {
            s.message = "Wrong email or password";
            html(x, Views.login(s));
            return;
        }
        sessions.values().remove(s); // new session id after login
        Session fresh = newSession(x);
        fresh.userId = (Integer) users.get(0).get("id");
        fresh.name = (String) users.get(0).get("name");
        fresh.role = (String) users.get(0).get("role");
        redirect(x, "/");
    }

    // ---------- customer and administrator actions ----------
    private void home(HttpExchange x, Session s)
            throws IOException, SQLException {
        Map<String, String> query = parse(x.getRequestURI().getRawQuery());
        String start = query.getOrDefault("start", "");
        String end = query.getOrDefault("end", "");
        int days = 0;
        List<Map<String, Object>> vehicles = null;
        if (!start.isEmpty() && !end.isEmpty()) {
            try {
                days = BookingService.countDays(start, end);
                vehicles = booking.available(start, end);
            } catch (IllegalArgumentException e) {
                s.message = e.getMessage();
            }
        }
        html(x, Views.home(s, start, end, days, vehicles));
    }

    private void addVehicle(HttpExchange x, Session s,
            Map<String, String> form) throws IOException, SQLException {
        String name = form.getOrDefault("name", "").strip();
        String type = form.getOrDefault("type", "");
        String rate = form.getOrDefault("rate", "");
        if (!name.isEmpty() && List.of("Car", "Bike", "Scooter")
                .contains(type) && rate.matches("[1-9]\\d{0,5}")) {
            database.addVehicle(name, type, Integer.parseInt(rate));
            s.message = "Vehicle added";
        } else {
            s.message = "Enter correct vehicle details";
        }
        redirect(x, "/admin");
    }

    // ---------- security and response helpers ----------
    private boolean allowed(HttpExchange x, Session s, String role)
            throws IOException {
        if (s.userId == null) {
            s.message = "Please log in first";
            redirect(x, "/login");
            return false;
        }
        if (!role.equals(s.role)) {
            error(x, 403, "Access denied");
            return false;
        }
        return true;
    }

    private Session session(HttpExchange x) {
        String cookies = x.getRequestHeaders().getFirst("Cookie");
        if (cookies != null) {
            for (String cookie : cookies.split(";")) {
                String[] pair = cookie.strip().split("=", 2);
                if (pair.length == 2 && pair[0].equals("SID")
                        && sessions.containsKey(pair[1])) {
                    return sessions.get(pair[1]);
                }
            }
        }
        return newSession(x);
    }

    private Session newSession(HttpExchange x) {
        String id = PasswordUtil.token();
        Session s = new Session();
        sessions.put(id, s);
        x.getResponseHeaders().set("Set-Cookie",
                "SID=" + id + "; Path=/; HttpOnly; SameSite=Lax");
        return s;
    }

    private static int id(String path) {
        return Integer.parseInt(path.substring(path.lastIndexOf('/') + 1));
    }

    private static Map<String, String> parse(String data) {
        Map<String, String> values = new HashMap<>();
        if (data != null) {
            for (String part : data.split("&")) {
                String[] pair = part.split("=", 2);
                if (pair.length == 2) {
                    values.put(decode(pair[0]), decode(pair[1]));
                }
            }
        }
        return values;
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    private static void send(HttpExchange x, int status, String type,
            byte[] body) throws IOException {
        x.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        x.sendResponseHeaders(status, body.length);
        x.getResponseBody().write(body);
    }

    private static void html(HttpExchange x, String page) throws IOException {
        send(x, 200, "text/html", page.getBytes(StandardCharsets.UTF_8));
    }

    private static void error(HttpExchange x, int status, String text)
            throws IOException {
        send(x, status, "text/plain", text.getBytes(StandardCharsets.UTF_8));
    }

    private static void redirect(HttpExchange x, String to)
            throws IOException {
        x.getResponseHeaders().set("Location", to);
        x.sendResponseHeaders(303, -1);
    }
}
