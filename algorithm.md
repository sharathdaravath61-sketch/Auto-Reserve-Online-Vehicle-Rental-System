# Vehicle Rental System - Algorithm

## Reservation Workflow

1. User registration and login:
   Allow customers to create an account and log in using their credentials.

2. User authentication:
   Validate the login details and identify the user's role.

3. Vehicle searching and filtering:
   Accept the rental start date and end date and display available vehicles.

4. Vehicle availability checking:
   Check existing confirmed bookings to identify date overlaps.

5. Vehicle reservation:
   Validate the selected vehicle and requested rental dates.

6. Booking details collection:
   Collect the customer ID, vehicle ID, start date and end date.

7. Amount calculation:
   Calculate the rental amount using the formula:

   Amount = Number of Rental Days × Daily Rate

8. Booking confirmation:
   Save the booking in the database and display the booking confirmation.

9. Booking cancellation:
   Allow customers to cancel their own confirmed bookings and release the reserved dates.

## Double Booking Prevention

- Begin a database transaction.
- Check whether an existing confirmed booking overlaps the requested dates.
- If an overlapping booking exists, reject the reservation.
- Otherwise, calculate the rental amount and save the booking.
- Commit the transaction after successful booking.
- Roll back the transaction if the booking fails.

## Implementation Notes

The Auto Reserve application is implemented using Java 17, SQLite and JDBC. The reservation workflow includes vehicle availability checking, booking, cancellation and automatic amount calculation.

Online payment processing, driving licence verification, GPS tracking and notifications are not implemented in the current version. They are planned as future enhancements.
