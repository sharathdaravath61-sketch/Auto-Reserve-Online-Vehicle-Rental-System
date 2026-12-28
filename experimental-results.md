# Experimental Results

## Automated Test Cases

The application was tested using 13 automated test cases. Each test started with a new empty database.

| No. | Test Case | Expected Result | Status |
|---|---|---|---|
| 1 | Register and login | User is signed in | Pass |
| 2 | Register same email again | Rejected | Pass |
| 3 | Login with wrong details | Error shown | Pass |
| 4 | Book a car for 3 days | Amount Rs 4500 | Pass |
| 5 | Overlapping booking | Not available | Pass |
| 6 | Booking from the next day | Confirmed | Pass |
| 7 | Past start date | Rejected | Pass |
| 8 | End date before start | Rejected | Pass |
| 9 | Cancel, then rebook | Confirmed | Pass |
| 10 | Cancel another user's booking | Booking not found | Pass |
| 11 | Customer opens admin page | Access denied (403) | Pass |
| 12 | Administrator adds vehicle | Vehicle listed | Pass |
| 13 | Form without CSRF token | Request refused (400) | Pass |

## Test Results

- Total test cases: 13
- Successful tests: 13
- Failed tests: 0

## Discussion

All thirteen automated tests passed successfully. The application rejected overlapping and invalid bookings, released vehicle dates after cancellation, and prevented customers from accessing administrator pages.

The tests were performed on a single computer. Performance with many simultaneous users was not measured.

## Limitations

Online payment processing, identity document verification, and notifications are not implemented in the current version. These features are considered future enhancements.
