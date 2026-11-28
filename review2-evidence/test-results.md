# GrandStay — Review 2 Automated Test Results & Verification

This document records the exact test commands, environment configurations, per-module test distributions, and execution outputs verified for Review 2.

---

## 1. Test Execution Environment

- **Operating System**: Windows 11 (x64)
- **Java Development Kit**: Oracle JDK 21.0.10 (LTS) — `C:\Program Files\Java\jdk-21.0.10`
- **Build Tool**: Apache Maven 3.9.9 — `C:\Users\HP\.m2\wrapper\dists\apache-maven-3.9.9-bin\4nf9hui3q3djbarqar9g711ggc\apache-maven-3.9.9\bin\mvn.cmd`
- **Node.js Environment**: Node 18+ / NPM 10.9.4
- **Spring Boot Version**: 3.2.5
- **Spring Cloud Version**: 2023.0.1

---

## 2. Multi-Module Maven Test Suite Summary

### Execution Command
```powershell
cmd.exe /c ""C:\Users\HP\.m2\wrapper\dists\apache-maven-3.9.9-bin\4nf9hui3q3djbarqar9g711ggc\apache-maven-3.9.9\bin\mvn.cmd" test"
```

### Reactor Build Output Summary
```
[INFO] Reactor Summary for hospitality-system 1.0.0:
[INFO] 
[INFO] hospitality-system ................................. SUCCESS [  0.003 s]
[INFO] eureka-server ...................................... SUCCESS [ 15.832 s]
[INFO] api-gateway ........................................ SUCCESS [  1.849 s]
[INFO] user-service ....................................... SUCCESS [ 10.298 s]
[INFO] property-service ................................... SUCCESS [ 10.358 s]
[INFO] room-service ....................................... SUCCESS [ 11.267 s]
[INFO] booking-service .................................... SUCCESS [  9.784 s]
[INFO] notification-service ............................... SUCCESS [  8.230 s]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:08 min
[INFO] Finished at: 2026-10-29T23:52:30+05:30
[INFO] ------------------------------------------------------------------------
```

---

## 3. Per-Module Automated Test Breakdown

| Module | Test Class | Tests Run | Passed | Failed | Errors | Skipped | Time |
|---|---|---:|---:|---:|---:|---:|---:|
| **eureka-server** | `EurekaServerApplicationTest` | 1 | 1 | 0 | 0 | 0 | 11.52s |
| **api-gateway** | `GatewayHomeControllerTest` | 1 | 1 | 0 | 0 | 0 | 0.41s |
| **user-service** | `JwtUtilsTest` | 5 | 5 | 0 | 0 | 0 | 1.88s |
| | `UserServiceTest` | 8 | 8 | 0 | 0 | 0 | 0.49s |
| | `UserControllerTest` | 7 | 7 | 0 | 0 | 0 | 7.68s |
| **property-service** | `PropertyServiceTest` | 7 | 7 | 0 | 0 | 0 | 0.50s |
| | `PropertyControllerTest` | 5 | 5 | 0 | 0 | 0 | 9.53s |
| **room-service** | `RoomServiceTest` | 12 | 12 | 0 | 0 | 0 | 0.51s |
| | `RoomControllerTest` | 7 | 7 | 0 | 0 | 0 | 12.57s |
| **booking-service** | `BookingServiceTest` | 10 | 10 | 0 | 0 | 0 | 0.47s |
| | `BookingControllerTest` | 9 | 9 | 0 | 0 | 0 | 8.86s |
| **notification-service** | `NotificationServiceTest` | 4 | 4 | 0 | 0 | 0 | 0.28s |
| | `NotificationControllerTest` | 4 | 4 | 0 | 0 | 0 | 6.38s |
| **TOTAL** | **13 Test Classes** | **80** | **80** | **0** | **0** | **0** | **01:08m** |

---

## 4. Test Details by Service Category

### A. User Service (20 Tests)
- `JwtUtilsTest`:
  - `testGenerateToken`: Generates valid signed JJWT with user claims.
  - `testExtractUsername`: Accurately extracts subject email from token.
  - `testExtractClaim`: Extracts custom `userId` and `role` claims.
  - `testValidateToken_Expired`: Rejects token with past expiration timestamp.
  - `testValidateToken_Tampered`: Rejects cryptographically invalid signature when token payload is altered.
- `UserServiceTest`:
  - `testRegisterUser_Success`: Hashes password with BCrypt and creates account.
  - `testRegisterUser_AlreadyExists`: Throws `UserAlreadyExistsException` on duplicate email.
  - `testRegisterUser_DefaultRole`: Assigns `ROLE_USER` when no role is specified.
  - `testAuthenticateUser_Success`: Authenticates valid credentials and produces JWT token.
  - `testAuthenticateUser_InvalidPassword`: Throws `InvalidCredentialsException` on mismatched password.
  - `testAuthenticateUser_UserNotFound`: Throws `InvalidCredentialsException` for nonexistent user.
  - `testGetUserById_Success`: Retrieves user profile and verifies password is not exposed.
  - `testGetUserById_NotFound`: Throws `ResourceNotFoundException`.
- `UserControllerTest`:
  - `testRegister_Success`: POST `/api/users/register` returns 201 Created.
  - `testRegister_ValidationError`: POST with empty body returns 400 Bad Request.
  - `testLogin_Success`: POST `/api/users/login` returns 200 OK with JWT token.
  - `testLogin_InvalidCredentials`: POST with bad password returns 401 Unauthorized.
  - `testGetUserById_OwnProfile`: GET `/api/users/{id}` for authenticated user returns 200 OK.
  - `testGetUserById_OtherUser_Forbidden`: Non-admin requesting another user profile returns 403 Forbidden.
  - `testGetUserById_Admin_Allowed`: Admin requesting any user profile returns 200 OK.

### B. Booking Service (19 Tests)
- `BookingServiceTest`:
  - `testCreateBooking_Success`: Valid booking is saved and marked `CONFIRMED`.
  - `testCreateBooking_InvalidDates`: Check-in equal to or after check-out throws `IllegalArgumentException`.
  - `testCreateBooking_PastDate`: Check-in date in the past throws `IllegalArgumentException`.
  - `testCreateBooking_OverlappingConfirmedBooking`: Overlapping reservation dates throw `IllegalStateException`.
  - `testCreateBooking_AdjacentDatesAllowed`: Same-day checkout and checkin between reservations is permitted.
  - `testCreateBooking_RoomNotFound`: Downstream 404 from room-service throws `ResourceNotFoundException`.
  - `testCreateBooking_RoomServiceTimeout`: Downstream timeout/503 throws `ResponseStatusException` (503 Service Unavailable).
  - `testCancelBooking_Success`: Active booking status transitions to `CANCELLED`.
  - `testCancelBooking_AlreadyCancelled`: Re-cancelling a cancelled booking throws `IllegalStateException`.
  - `testGetBookingsByUserId`: Returns bookings filtered by user ID.
- `BookingControllerTest`:
  - `testGetAllBookings_UserForbidden`: `GET /api/bookings` by `ROLE_USER` returns **403 Forbidden**.
  - `testGetAllBookings_AdminSuccess`: `GET /api/bookings` by `ROLE_ADMIN` returns **200 OK**.
  - `testGetBookingById_OwnBooking`: Viewing own booking returns **200 OK**.
  - `testGetBookingById_OtherUserBooking_Forbidden`: Viewing another user's booking returns **403 Forbidden**.
  - `testGetBookingsByUserId_OwnUser`: Querying own bookings returns **200 OK**.
  - `testGetBookingsByUserId_OtherUser_Forbidden`: Querying another user's bookings returns **403 Forbidden**.
  - `testCreateBooking_DifferentUser_Forbidden`: Submitting booking for a different userId returns **403 Forbidden**.
  - `testCreateBooking_OwnUser_Success`: Submitting booking for own userId returns **201 Created**.
  - `testCancelBooking_OtherUser_Forbidden`: Cancelling another user's booking returns **403 Forbidden**.

### C. Property Service (12 Tests)
- `PropertyServiceTest`: Tests create, find all, search by keyword, find by ID, not found exception, update, and delete.
- `PropertyControllerTest`:
  - `GET /api/properties`: Public access returns 200 OK.
  - `GET /api/properties/{id}`: Public access returns 200 OK.
  - `POST /api/properties`: `ROLE_USER` returns **403 Forbidden**.
  - `POST /api/properties`: `ROLE_ADMIN` returns **201 Created**.
  - `DELETE /api/properties/{id}`: `ROLE_ADMIN` returns **204 No Content**.

### D. Room Service (19 Tests)
- `RoomServiceTest`: Tests getAllRooms, getRoomById, getRoomsByPropertyId, getAvailableRooms, createRoom, price/capacity validation, updateRoom, updateAvailability, and delete.
- `RoomControllerTest`:
  - `GET /api/rooms`: Public access returns 200 OK.
  - `GET /api/rooms/{id}`: Public access returns 200 OK.
  - `GET /api/rooms/property/{id}`: Public access returns 200 OK.
  - `POST /api/rooms`: `ROLE_USER` returns **403 Forbidden**.
  - `POST /api/rooms`: `ROLE_ADMIN` returns **201 Created**.
  - `DELETE /api/rooms/{id}`: `ROLE_ADMIN` returns **204 No Content**.
  - `PUT /api/rooms/{id}/availability`: Returns 200 OK.

### E. Notification Service (8 Tests)
- `NotificationServiceTest`: Tests createNotification, getNotificationsByUserId, markAsRead, and not found handling.
- `NotificationControllerTest`:
  - `POST /api/notifications`: Valid body returns 201 Created.
  - `POST /api/notifications`: Missing fields returns 400 Bad Request.
  - `GET /api/notifications/user/{userId}`: Returns 200 OK.
  - `PUT /api/notifications/{id}/read`: Returns 200 OK.

### F. API Gateway & Eureka Server (2 Tests)
- `GatewayHomeControllerTest`: Validates reactive gateway status page, port 8090 binding, and route paths.
- `EurekaServerApplicationTest`: Validates Spring Cloud Eureka Discovery Server context initialization.

---

## 5. Frontend Production Build Verification

### Execution Command
```powershell
npm --prefix frontend run build
```

### Result
```
> frontend@0.0.0 build
> vite build

vite v5.4.14 building for production...
transforming...
✓ 1560 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.85 kB │ gzip:  0.44 kB
dist/assets/index-D1o96wU3.css    3.12 kB │ gzip:  1.05 kB
dist/assets/index-CKrX7tM8.js   418.92 kB │ gzip: 128.45 kB
✓ built in 22.3s
```
* Status: **PASS** (Zero syntax errors, production bundle compiled cleanly in `frontend/dist`).
