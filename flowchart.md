# Flowchart – Auto Reserve Vehicle Rental System

## System Workflow

```text
          START
            |
            v
       Open Application
            |
            v
      User Registration /
          Login
            |
            v
     Verify Login Details
            |
            v
       Login Successful?
          /       \
        No         Yes
        |           |
        v           v
   Show Error    Display Home Page
        |           |
        |           v
        |      Search Vehicles
        |           |
        |           v
        |    Select Required Vehicle
        |           |
        |           v
        |    Check Availability
        |           |
        |           v
        |    Vehicle Available?
        |       /       \
        |     No         Yes
        |     |           |
        |     v           v
        |  Show Message  Enter Booking Details
        |     |           |
        |     |           v
        |     |       Make Payment
        |     |           |
        |     |           v
        |     |     Payment Successful?
        |     |       /       \
        |     |     No         Yes
        |     |     |           |
        |     |     v           v
        |     |  Retry Payment  Confirm Booking
        |     |                 |
        |     |                 v
        |     |          Generate Confirmation
        |     |                 |
        |     |                 v
        |     |                END
        |     |
        +-----+----> Return to Search/Login
```

## Explanation

1. User opens the application.
2. User registers or logs into the system.
3. The system verifies login details.
4. Available vehicles are displayed.
5. User searches and selects a vehicle.
6. The system checks vehicle availability.
7. User enters booking details.
8. Payment is processed.
9. The system confirms the reservation after successful payment.
10. Booking confirmation is displayed.

## Result

The system provides a convenient online process for searching, booking and reserving vehicles.
