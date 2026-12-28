package com.autoreserve;

import java.util.List;
import java.util.Map;

/** HTML pages. All user data is escaped before it is printed. */
public final class Views {
    private Views() {
    }

    static String escape(Object value) {
        return String.valueOf(value).replace("&", "&amp;")
                .replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String token(Session s) {
        return "<input type='hidden' name='csrf' value='" + s.csrf + "'>";
    }

    /** Common layout: navigation bar, message and page body. */
    static String page(Session s, String body) {
        String links = "";
        if ("customer".equals(s.role)) {
            links = "<a href='/bookings'>My bookings</a>";
        } else if ("admin".equals(s.role)) {
            links = "<a href='/admin'>Admin panel</a>";
        }
        String account = s.userId == null
                ? "<a href='/login'>Login</a><a href='/register'>Register</a>"
                : "<form method='post' action='/logout'>" + token(s)
                  + escape(s.name) + " <button>Logout</button></form>";
        String message = s.message == null ? ""
                : "<p class='msg'>" + escape(s.message) + "</p>";
        s.message = null;
        return """
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport"
                        content="width=device-width, initial-scale=1">
                  <title>Auto Reserve</title>
                  <link rel="stylesheet" href="/style.css">
                </head>
                <body>
                <nav><b>Auto Reserve</b> <a href="/">Search</a> %s
                  <span>%s</span></nav>
                <main>%s%s</main>
                </body>
                </html>
                """.formatted(links, account, message, body);
    }

    static String home(Session s, String start, String end, int days,
            List<Map<String, Object>> vehicles) {
        StringBuilder html = new StringBuilder("""
                <h1>Rent a vehicle</h1>
                <form method="get" class="card">
                  <label>Start date
                    <input type="date" name="start" value="%s" required>
                  </label>
                  <label>End date
                    <input type="date" name="end" value="%s" required>
                  </label>
                  <button>Search</button>
                </form>
                """.formatted(escape(start), escape(end)));
        if (vehicles == null) {
            return page(s, html.toString());
        }
        html.append("<h2>Available vehicles (").append(days)
            .append(" day(s))</h2><table><tr><th>Vehicle</th><th>Type</th>")
            .append("<th>Rate/day</th><th>Total</th><th></th></tr>");
        for (Map<String, Object> v : vehicles) {
            html.append("""
                    <tr><td>%s</td><td>%s</td><td>Rs %s</td><td>Rs %d</td>
                    <td><form method="post" action="/book/%s">%s
                      <input type="hidden" name="start" value="%s">
                      <input type="hidden" name="end" value="%s">
                      <button>Book now</button></form></td></tr>
                    """.formatted(escape(v.get("name")),
                    escape(v.get("type")), v.get("rate"),
                    days * (int) v.get("rate"), v.get("id"), token(s),
                    escape(start), escape(end)));
        }
        if (vehicles.isEmpty()) {
            html.append("<tr><td colspan='5'>No vehicle is free for these "
                    + "dates.</td></tr>");
        }
        return page(s, html.append("</table>").toString());
    }

    static String login(Session s) {
        return page(s, """
                <h1>Login</h1>
                <form method="post" class="card narrow">%s
                  <label>Email <input type="email" name="email" required>
                  </label>
                  <label>Password
                    <input type="password" name="password" required>
                  </label>
                  <button>Login</button>
                </form>
                """.formatted(token(s)));
    }

    static String register(Session s) {
        return page(s, """
                <h1>Create account</h1>
                <form method="post" class="card narrow">%s
                  <label>Full name <input name="name" required></label>
                  <label>Email <input type="email" name="email" required>
                  </label>
                  <label>Password
                    <input type="password" name="password"
                           minlength="6" required>
                  </label>
                  <button>Register</button>
                </form>
                """.formatted(token(s)));
    }

    static String bookings(Session s, List<Map<String, Object>> rows) {
        StringBuilder html = new StringBuilder("<h1>My bookings</h1><table>"
                + "<tr><th>No.</th><th>Vehicle</th><th>From</th><th>To</th>"
                + "<th>Amount</th><th>Status</th><th></th></tr>");
        for (Map<String, Object> b : rows) {
            String cancel = "CONFIRMED".equals(b.get("status"))
                    ? "<form method='post' action='/cancel/" + b.get("id")
                      + "'>" + token(s) + "<button>Cancel</button></form>"
                    : "";
            html.append("<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td>"
                    .formatted(b.get("id"), escape(b.get("vehicle")),
                            escape(b.get("start")), escape(b.get("end"))))
                .append("<td>Rs %s</td><td>%s</td><td>%s</td></tr>"
                    .formatted(b.get("amount"), b.get("status"), cancel));
        }
        if (rows.isEmpty()) {
            html.append("<tr><td colspan='7'>You have no bookings yet."
                    + "</td></tr>");
        }
        return page(s, html.append("</table>").toString());
    }

    static String admin(Session s, List<Map<String, Object>> vehicles,
            List<Map<String, Object>> rows) {
        StringBuilder html = new StringBuilder("""
                <h1>Admin panel</h1>
                <form method="post" action="/admin/add" class="card">%s
                  <label>Vehicle name <input name="name" required></label>
                  <label>Type <select name="type"><option>Car</option>
                    <option>Bike</option><option>Scooter</option></select>
                  </label>
                  <label>Rate per day
                    <input type="number" name="rate" min="1" required>
                  </label>
                  <button>Add vehicle</button>
                </form>
                <h2>Vehicles</h2>
                <table><tr><th>Name</th><th>Type</th><th>Rate</th>
                  <th>State</th><th></th></tr>
                """.formatted(token(s)));
        for (Map<String, Object> v : vehicles) {
            boolean active = (int) v.get("active") == 1;
            html.append("""
                    <tr><td>%s</td><td>%s</td><td>Rs %s</td><td>%s</td>
                    <td><form method="post" action="/admin/toggle/%s">%s
                      <button>%s</button></form></td></tr>
                    """.formatted(escape(v.get("name")),
                    escape(v.get("type")), v.get("rate"),
                    active ? "Active" : "Disabled", v.get("id"), token(s),
                    active ? "Disable" : "Enable"));
        }
        html.append("</table><h2>All bookings</h2><table><tr><th>No.</th>"
                + "<th>Customer</th><th>Vehicle</th><th>From</th><th>To</th>"
                + "<th>Amount</th><th>Status</th></tr>");
        for (Map<String, Object> b : rows) {
            html.append("<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td>"
                    .formatted(b.get("id"), escape(b.get("customer")),
                            escape(b.get("vehicle")), escape(b.get("start"))))
                .append("<td>%s</td><td>Rs %s</td><td>%s</td></tr>"
                    .formatted(escape(b.get("end")), b.get("amount"),
                            b.get("status")));
        }
        return page(s, html.append("</table>").toString());
    }
}
