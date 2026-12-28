# Auto Reserve: Online Vehicle Rental System

A web application written in Java. Customers search for vehicles by date, book
and cancel; an administrator manages the fleet.

## Requirements
- JDK 17 or later
- Apache Maven (internet is needed the first time, to download libraries)

## Run
    mvn compile exec:java
Then open http://127.0.0.1:5000

## Test
    mvn test

Demo administrator: `admin@autoreserve.local` / `admin123` (set `ADMIN_EMAIL`
and `ADMIN_PASSWORD` before real use).

## Folder structure
    pom.xml                      build file and libraries
    src/main/java/com/autoreserve
        App.java                 web server, pages, login, roles
        BookingService.java      availability, booking, cancellation
        Database.java            tables and SQL helpers
        PasswordUtil.java        password hashing and tokens
        Session.java             data kept for one browser
        Views.java               HTML pages
    src/main/resources/style.css
    src/test/java/com/autoreserve/AppTest.java   13 automated tests

## Team (II B.Tech I Semester, CSE Cyber Security)
| Roll Number | Name |
|---|---|
| 25X01A6227 | D. Sharath |
| 25X01A6204 | A. Sai Praneeh |
| 25X01A6223 | Chanchal Kumari |
| 25X01A6210 | B. Ganesh |
| 24X01A6217 | B. Anandh |
