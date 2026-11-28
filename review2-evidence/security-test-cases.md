# GrandStay — Review 2 Security Test Cases & Individual Contribution Audit

**Primary Contributor**: Student Reviewee  
**Focus Area**: JWT Authentication, Role-Based Access Control (RBAC), Microservice Security Filters, and IDOR/BOLA Protection  
**Target Services**: `user-service` (:8081), `booking-service` (:8084), `property-service` (:8082), `room-service` (:8083), `api-gateway` (:8090)

---

## 1. Security Architecture Overview

The GrandStay security model utilizes stateless JSON Web Token (JWT) authentication with distributed authorization enforcement across microservices:

1. **Authentication Provider (`user-service`)**:
   - Accepts registration requests, hashes passwords with `BCryptPasswordEncoder` (strength 10), and stores user credentials in `hospitality_user_db`.
   - On login, verifies the cleartext password against the BCrypt hash.
   - Upon successful credential verification, issues an HMAC-SHA256 signed JWT containing the user's `sub` (email), `userId`, and `role`.
2. **Stateless Propagation (`JwtAuthenticationFilter`)**:
   - Each downstream microservice (`booking-service`, `property-service`, `room-service`, `user-service`) registers a custom `JwtAuthenticationFilter` before `UsernamePasswordAuthenticationFilter`.
   - The filter intercepts `Authorization: Bearer <token>`, verifies the signature and expiration using `JwtUtils`, parses claims into a custom `UserPrincipal`, and populates Spring's `SecurityContextHolder` with `UsernamePasswordAuthenticationToken` having authorities formatted as `ROLE_USER` or `ROLE_ADMIN`.
3. **Defense-in-Depth Endpoint Protection**:
   - Filter-chain security rules in `SecurityConfig.java` define coarse-grained method-level or URL-level access.
   - Fine-grained `@PreAuthorize` method annotations and programmatic ownership checks (`SecurityUtils`) verify object-level ownership on sensitive entities.

---

## 2. Security Test Matrix

| ID | Test Category | Target Component | Scenario Tested | Expected Result | Automated Test File | Status |
|---|---|---|---|---|---|---|
| **SEC-01** | Password Security | `user-service` | Password hashing upon registration | Password hashed with BCrypt; raw password never persisted | `UserServiceTest.java` | **PASS** |
| **SEC-02** | Data Leakage Prevention | `user-service` | User profile / login API responses | Responses return `UserDTO` with no password or hash field | `UserServiceTest.java` | **PASS** |
| **SEC-03** | Authentication | `user-service` | Invalid password during login | `InvalidCredentialsException` thrown; returns HTTP 401 | `UserControllerTest.java` | **PASS** |
| **SEC-04** | Authentication | `user-service` | Non-existent user login | Returns generic HTTP 401 (prevents user enumeration) | `UserControllerTest.java` | **PASS** |
| **SEC-05** | Token Cryptography | `user-service` | JJWT signature verification | Token signed with HS256 secret; claims intact | `JwtUtilsTest.java` | **PASS** |
| **SEC-06** | Token Cryptography | `user-service` | Tampered token payload | Signature verification fails; returns false | `JwtUtilsTest.java` | **PASS** |
| **SEC-07** | Token Cryptography | `user-service` | Expired token | Expiration check fails; returns false | `JwtUtilsTest.java` | **PASS** |
| **SEC-08** | RBAC Privilege Escalation | `property-service` | `ROLE_USER` attempts `POST /api/properties` | Rejected with HTTP 403 Forbidden | `PropertyControllerTest.java` | **PASS** |
| **SEC-09** | RBAC Administration | `property-service` | `ROLE_ADMIN` creates property | Accepted with HTTP 201 Created | `PropertyControllerTest.java` | **PASS** |
| **SEC-10** | RBAC Privilege Escalation | `room-service` | `ROLE_USER` attempts `POST /api/rooms` | Rejected with HTTP 403 Forbidden | `RoomControllerTest.java` | **PASS** |
| **SEC-11** | BOLA / IDOR Prevention | `booking-service` | `ROLE_USER` calls `GET /api/bookings` | Rejected with HTTP 403 Forbidden (Admin only) | `BookingControllerTest.java` | **PASS** |
| **SEC-12** | BOLA / IDOR Prevention | `booking-service` | `ROLE_USER` views another guest's booking | Rejected with HTTP 403 Forbidden | `BookingControllerTest.java` | **PASS** |
| **SEC-13** | BOLA / IDOR Prevention | `booking-service` | `ROLE_USER` views own booking | Allowed with HTTP 200 OK | `BookingControllerTest.java` | **PASS** |
| **SEC-14** | BOLA / IDOR Prevention | `booking-service` | `ROLE_USER` creates booking for another userId | Rejected with HTTP 403 Forbidden | `BookingControllerTest.java` | **PASS** |
| **SEC-15** | BOLA / IDOR Prevention | `booking-service` | `ROLE_USER` cancels another user's booking | Rejected with HTTP 403 Forbidden | `BookingControllerTest.java` | **PASS** |
| **SEC-16** | BOLA / IDOR Prevention | `booking-service` | `ROLE_USER` cancels own booking | Allowed with HTTP 200 OK; status -> CANCELLED | `BookingControllerTest.java` | **PASS** |
| **SEC-17** | IDOR Profile Protection | `user-service` | `ROLE_USER` requests another user's profile | Rejected with HTTP 403 Forbidden | `UserControllerTest.java` | **PASS** |
| **SEC-18** | Business Logic Integrity | `booking-service` | Double booking attempt for overlapping dates | Rejected with HTTP 400/409 (IllegalStateException) | `BookingServiceTest.java` | **PASS** |
| **SEC-19** | Business Logic Integrity | `booking-service` | Past date reservation attempt | Rejected with HTTP 400 (IllegalArgumentException) | `BookingServiceTest.java` | **PASS** |
| **SEC-20** | Inter-Service Resilience | `booking-service` | Downstream `room-service` unreachable | Handled gracefully with HTTP 503 (no 404 mask) | `BookingServiceTest.java` | **PASS** |

---

## 3. Deep Dive: BOLA/IDOR Remediation in Booking Service

### Vulnerability Identified Prior to Review 2
In the initial baseline, `BookingController.java` exposed `GET /api/bookings` with no role restriction beyond requiring an authenticated token:
```java
// BEFORE (VULNERABLE)
@GetMapping
public ResponseEntity<List<BookingResponse>> getAllBookings() {
    List<BookingResponse> bookings = bookingService.getAllBookings();
    return ResponseEntity.ok(bookings); // Any logged in guest could see all reservations!
}
```
Furthermore, `GET /api/bookings/{id}` and `PUT /api/bookings/{id}/cancel` took an ID without checking if `booking.getUserId().equals(currentAuthenticatedUser)`.

### Remediation Implemented
1. **Security Context Identity Extraction**:
   Created [UserPrincipal.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/UserPrincipal.java) and [SecurityUtils.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/SecurityUtils.java).
   When `JwtAuthenticationFilter` validates the token, it sets:
   ```java
   UserPrincipal principal = new UserPrincipal(userId, username, role);
   UsernamePasswordAuthenticationToken auth =
       new UsernamePasswordAuthenticationToken(principal, null, authorities);
   SecurityContextHolder.getContext().setAuthentication(auth);
   ```

2. **Server-Side Authorization Checks in `BookingController.java`**:
   ```java
   @GetMapping
   @PreAuthorize("hasRole('ADMIN')")
   public ResponseEntity<List<BookingResponse>> getAllBookings() {
       return ResponseEntity.ok(bookingService.getAllBookings());
   }

   @GetMapping("/{id}")
   public ResponseEntity<BookingResponse> getBookingById(@PathVariable("id") Long id) {
       BookingResponse booking = bookingService.getBookingById(id);
       if (!SecurityUtils.isOwnerOrAdmin(booking.getUserId())) {
           throw new AccessDeniedException("You are not authorized to view this booking");
       }
       return ResponseEntity.ok(booking);
   }

   @PostMapping
   public ResponseEntity<BookingResponse> createBooking(@Valid @RequestBody BookingRequest request) {
       if (!SecurityUtils.isOwnerOrAdmin(request.getUserId())) {
           throw new AccessDeniedException("You cannot create a booking for another user");
       }
       return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBooking(request));
   }

   @PutMapping("/{id}/cancel")
   public ResponseEntity<BookingResponse> cancelBooking(@PathVariable("id") Long id) {
       BookingResponse booking = bookingService.getBookingById(id);
       if (!SecurityUtils.isOwnerOrAdmin(booking.getUserId())) {
           throw new AccessDeniedException("You are not authorized to cancel this booking");
       }
       return ResponseEntity.ok(bookingService.cancelBooking(id));
   }
   ```

3. **HTTP 403 Response Mapping**:
   In [GlobalExceptionHandler.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/exception/GlobalExceptionHandler.java):
   ```java
   @ExceptionHandler(AccessDeniedException.class)
   public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
       Map<String, Object> body = new HashMap<>();
       body.put("timestamp", LocalDateTime.now());
       body.put("status", HttpStatus.FORBIDDEN.value());
       body.put("error", "Forbidden");
       body.put("message", ex.getMessage());
       return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
   }
   ```

---

## 4. Double Booking Prevention & Concurrency Verification

### Date Overlap Logic
`BookingRepository.java` uses the standard interval overlap condition:
```sql
SELECT COUNT(b) > 0 FROM Booking b
WHERE b.roomId = :roomId
  AND b.status = 'CONFIRMED'
  AND b.checkInDate < :checkOutDate
  AND b.checkOutDate > :checkInDate
```
- **Case 1 (Exact Overlap)**: Existing [2026-11-01 to 2026-11-05], New [2026-11-01 to 2026-11-05] -> Blocked.
- **Case 2 (Internal Overlap)**: New [2026-11-02 to 2026-11-03] -> Blocked.
- **Case 3 (Straddling Overlap)**: New [2026-10-30 to 2026-11-02] -> Blocked.
- **Case 4 (Adjacent Booking)**: New [2026-11-05 to 2026-11-07] -> Allowed (guest A checks out on the 5th, guest B checks in on the 5th).
- **Case 5 (Cancelled Booking)**: Existing booking with status `CANCELLED` does not block new reservations.

### Concurrency Lock Scope & Review Limitations
- `BookingService.java` executes date verification and persistence inside a JVM-level lock:
  ```java
  Object lock = roomLocks.computeIfAbsent(request.getRoomId(), k -> new Object());
  synchronized (lock) {
      // 1. Verify overlap query
      // 2. Fetch room details
      // 3. Save booking
  }
  ```
- **Auditor Note for Review**: This prevents race conditions between concurrent threads running on the **same JVM node**. If the service is scaled to multiple clustered nodes behind Eureka, an external distributed lock (e.g., Redis Redisson or SQL pessimistic write locks) is required for distributed concurrency safety.
