# GrandStay — Review 2 Live Demonstration Checklist & Evaluator Guide

This step-by-step checklist is prepared for the 5–10 minute Review 2 evaluation session. It demonstrates automated test validation, JWT security, role-based authorization, BOLA/IDOR prevention, inter-service resilience, and core booking flows.

---

## Part 1: Automated Test Demonstration (2 Minutes)

Run the full automated test suite to demonstrate that all 7 active microservice modules have verified automated unit and security tests.

### Step 1.1: Run Multi-Module Maven Test Suite
Open PowerShell in `D:\KLU\SOAP\PROJECT` and run:
```powershell
cmd.exe /c ""C:\Users\HP\.m2\wrapper\dists\apache-maven-3.9.9-bin\4nf9hui3q3djbarqar9g711ggc\apache-maven-3.9.9\bin\mvn.cmd" test"
```
* **Expected Result**: `BUILD SUCCESS` across all modules:
  - `eureka-server`: 1 test passed
  - `api-gateway`: 1 test passed
  - `user-service`: 20 tests passed
  - `property-service`: 12 tests passed
  - `room-service`: 19 tests passed
  - `booking-service`: 19 tests passed
  - `notification-service`: 8 tests passed
  - **Total**: **80 tests run, 80 passed, 0 failures, 0 skipped**.

### Step 1.2: Demonstrate Frontend Build Cleanliness
```powershell
npm --prefix frontend run build
```
* **Expected Result**: Vite compiles with `✓ 1560 modules transformed` and generates output in `dist/`.

---

## Part 2: Security & Individual Contribution Demonstration (4 Minutes)

This part highlights the **JWT Authentication, Security Filters, and IDOR/BOLA Protection** (the core individual contribution).

### Step 2.1: User Registration & BCrypt Password Hashing
Demonstrate that when a user registers, their password is encrypted using BCrypt before persistence, and the password hash is NEVER leaked in the response.

* **API Call**:
```bash
curl -X POST http://localhost:8090/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Alice Guest",
    "email": "alice@example.com",
    "password": "Password123!",
    "phone": "1234567890"
  }'
```
* **Expected Response**: `201 Created` returning `user_id`, `name`, `email`, and `role: "ROLE_USER"`. **No password or hash is exposed.**

### Step 2.2: Login & JWT Token Issuance
* **API Call**:
```bash
curl -X POST http://localhost:8090/api/users/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "alice@example.com",
    "password": "Password123!"
  }'
```
* **Expected Response**: `200 OK` returning `token: "eyJhbGciOiJIUzI1Ni..."` and user details.
* **Talking Point**: Explain that the token contains the subject email, `userId`, and `role`, signed cryptographically using HMAC-SHA256 with a 24-hour expiration.

### Step 2.3: Demonstrate BOLA / IDOR Protection (Critical Fix)
Show that an ordinary guest with `ROLE_USER` CANNOT list all bookings across all guests.

* **API Call**:
```bash
curl -i -X GET http://localhost:8090/api/bookings \
  -H "Authorization: Bearer <ALICE_USER_TOKEN>"
```
* **Expected Response**: **`403 Forbidden`**
  ```json
  {
    "status": 403,
    "error": "Forbidden",
    "message": "Access Denied"
  }
  ```
* **Talking Point**: Point out that previously this endpoint lacked role checks. We added `@PreAuthorize("hasRole('ADMIN')")` in `BookingController.java` to prevent massive data exposure.

### Step 2.4: Demonstrate Admin Access
Log in with admin credentials (`admin@grandstay.com` / `admin123`) and query the same endpoint:
* **API Call**:
```bash
curl -i -X GET http://localhost:8090/api/bookings \
  -H "Authorization: Bearer <ADMIN_TOKEN>"
```
* **Expected Response**: **`200 OK`** returning the list of bookings.

### Step 2.5: Demonstrate Object-Level Ownership Protection
Show that Alice cannot view or cancel Bob's reservation:
* **API Call**:
```bash
# Alice (User ID 2) attempts to view Booking #99 belonging to Bob (User ID 3)
curl -i -X GET http://localhost:8090/api/bookings/99 \
  -H "Authorization: Bearer <ALICE_USER_TOKEN>"
```
* **Expected Response**: **`403 Forbidden`**
  ```json
  {
    "status": 403,
    "error": "Forbidden",
    "message": "You are not authorized to view this booking"
  }
  ```
* **Talking Point**: We introduced `SecurityUtils.isOwnerOrAdmin()` which inspects the authenticated `UserPrincipal` extracted from the JWT and compares it against the booking's owner ID.

### Step 2.6: Demonstrate Tampered Token Rejection
Modify a single character in the JWT payload and send it:
* **Expected Response**: **`401 Unauthorized`** (Cryptographic signature verification failure in `JwtAuthenticationFilter`).

---

## Part 3: Booking Concurrency & Business Logic (3 Minutes)

### Step 3.1: Date Overlap Rejection
Demonstrate that the booking engine rejects overlapping reservations for the same room.

1. Create a confirmed booking for Room 101 from `2026-12-10` to `2026-12-15`.
   * **Expected Response**: `201 Created`
2. Attempt a second booking for Room 101 from `2026-12-12` to `2026-12-14` (internal overlap).
   * **Expected Response**: **`400 Bad Request` / `409 Conflict`** with message: `"Room is not available for the selected dates"`.

### Step 3.2: Adjacent Date Acceptance
Attempt a booking for Room 101 with check-in on `2026-12-15` and check-out on `2026-12-18`.
* **Expected Response**: **`201 Created`** (demonstrates that same-day check-in/check-out does not conflict).

### Step 3.3: Cancellation and Availability Release
1. Cancel the initial booking (`PUT /api/bookings/{id}/cancel`).
   * **Expected Response**: `200 OK` (Status updated to `CANCELLED`).
2. Re-attempt the previously blocked dates (`2026-12-10` to `2026-12-15`).
   * **Expected Response**: **`201 Created`** (demonstrates availability was immediately restored).

---

## Part 4: API Gateway & Discovery (1 Minute)

1. Open `http://localhost:8761/` in the browser to show Netflix Eureka service discovery with all microservices registered as `UP (1)`.
2. Open `http://localhost:8090/` to show the Spring Cloud Gateway status dashboard displaying active routes.
3. Open `http://localhost:5173/` to show the React frontend functioning through the gateway.
