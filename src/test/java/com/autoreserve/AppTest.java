package com.autoreserve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Automated tests. Run: mvn test */
class AppTest {
    @TempDir
    Path folder;
    private HttpServer server;
    private HttpClient client;

    @BeforeEach
    void start() throws Exception {
        server = new App(folder.resolve("test.db").toString()).start(0);
        client = browser();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    private URI url(String path) {
        return URI.create("http://127.0.0.1:"
                + server.getAddress().getPort() + path);
    }

    private HttpResponse<String> get(HttpClient c, String path)
            throws Exception {
        return c.send(HttpRequest.newBuilder(url(path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(HttpClient c, String path, String body)
            throws Exception {
        return c.send(HttpRequest.newBuilder(url(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** Post a form with the CSRF token; values are name, value pairs. */
    private String post(HttpClient c, String path, String... values)
            throws Exception {
        Matcher m = Pattern.compile("name='csrf' value='(.*?)'")
                .matcher(get(c, "/login").body());
        String token = "";
        while (m.find()) {
            if (m.group(1) != null) {
                token = m.group(1);
            }
        }
        StringBuilder body = new StringBuilder("csrf=" + token);
        for (int i = 0; i < values.length; i += 2) {
            body.append('&').append(values[i]).append('=').append(
                    URLEncoder.encode(values[i + 1], StandardCharsets.UTF_8));
        }
        return send(c, path, body.toString()).body();
    }

    private String signIn(HttpClient c, String email) throws Exception {
        post(c, "/register", "name", "Asha", "email", email,
                "password", "secret1");
        return post(c, "/login", "email", email, "password", "secret1");
    }

    private String book(int first, int last) throws Exception {
        return post(client, "/book/1",
                "start", LocalDate.now().plusDays(first).toString(),
                "end", LocalDate.now().plusDays(last).toString());
    }

    private void assertShows(String text, String page) {
        assertTrue(page.contains(text), "Page does not show: " + text);
    }

    @Test
    void registerAndLogin() throws Exception {
        assertShows("Logout", signIn(client, "asha@example.com"));
    }

    @Test
    void duplicateEmailRejected() throws Exception {
        signIn(client, "asha@example.com");
        assertShows("already registered", post(client, "/register",
                "name", "B", "email", "asha@example.com",
                "password", "secret1"));
    }

    @Test
    void wrongPasswordRejected() throws Exception {
        assertShows("Wrong email or password", post(client, "/login",
                "email", "x@y.com", "password", "nope12"));
    }

    @Test
    void bookVehicle() throws Exception {
        signIn(client, "asha@example.com");
        assertShows("Amount: Rs 4500", book(1, 3));
    }

    @Test
    void overlapRejected() throws Exception {
        signIn(client, "asha@example.com");
        book(1, 3);
        assertShows("not available", book(3, 5));
    }

    @Test
    void nextDayAllowed() throws Exception {
        signIn(client, "asha@example.com");
        book(1, 3);
        assertShows("confirmed", book(4, 5));
    }

    @Test
    void pastDateRejected() throws Exception {
        signIn(client, "asha@example.com");
        assertShows("in the past", book(-2, 1));
    }

    @Test
    void wrongDateOrderRejected() throws Exception {
        signIn(client, "asha@example.com");
        assertShows("before start date", book(5, 2));
    }

    @Test
    void cancelReleasesDates() throws Exception {
        signIn(client, "asha@example.com");
        book(1, 3);
        post(client, "/cancel/1");
        assertShows("confirmed", book(1, 3));
    }

    @Test
    void cannotCancelOthersBooking() throws Exception {
        signIn(client, "asha@example.com");
        book(1, 3);
        HttpClient other = browser();
        signIn(other, "ravi@example.com");
        assertShows("Booking not found", post(other, "/cancel/1"));
    }

    @Test
    void customerBlockedFromAdmin() throws Exception {
        signIn(client, "asha@example.com");
        assertEquals(403, get(client, "/admin").statusCode());
    }

    @Test
    void adminAddsVehicle() throws Exception {
        post(client, "/login", "email", "admin@autoreserve.local",
                "password", "admin123");
        assertShows("Tata Nexon", post(client, "/admin/add",
                "name", "Tata Nexon", "type", "Car", "rate", "2200"));
    }

    @Test
    void missingTokenRejected() throws Exception {
        assertEquals(400, send(client, "/login", "").statusCode());
    }
}
