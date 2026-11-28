# GrandStay — Review 2 Technical Audit & Baseline Report

**Project**: GrandStay — Multi-Property Hospitality Reservation & Management System  
**Target Environment**: Java 21, Spring Boot 3.2.5, Spring Cloud 2023.0.1, React (Vite), MySQL 8  
**Audit Date**: October 2026 (Review 2 Technical Evaluation)

---

## 1. Executive Summary

A comprehensive technical audit of the GrandStay microservices architecture was conducted to prepare for Review 2. The system consists of 7 active backend components orchestrated via Netflix Eureka service discovery, Spring Cloud API Gateway, and a React single-page frontend.

### Pre-Audit Deficits Discovered
1. **Zero Active Test Coverage**: The active root Maven microservice modules contained 0 test classes in their respective `src/test` directories. The only test files in the repository were located in legacy/sandbox directories ([EurekaServer](file:///D:/KLU/SOAP/PROJECT/EurekaServer), [junit-demo](file:///D:/KLU/SOAP/PROJECT/junit-demo), and [MS1.2](file:///D:/KLU/SOAP/PROJECT/MS1.2)) which are disconnected from the root reactor POM.
2. **Broken Object-Level Authorization (BOLA / IDOR) in Booking Service**:
   - `GET /api/bookings` was accessible to any authenticated user with `ROLE_USER`, allowing any guest to dump all bookings across the entire enterprise.
   - `GET /api/bookings/{id}` and `PUT /api/bookings/{id}/cancel` only verified that a JWT was present, but did not verify whether the authenticated user owned the booking or had administrative privileges.
   - `POST /api/bookings` accepted `userId` from the request body without checking if it matched the authenticated caller, allowing a user to book under someone else's identity.
   - `GET /api/bookings/user/{userId}` allowed any user to inspect another user's booking history simply by passing their `userId`.
3. **Flawed Downstream Error Handling in Booking Service**:
   - `fetchRoomDetails()` in `BookingService.java` caught `Exception` generically and rethrew `ResourceNotFoundException("Room not found...")`, masking connection timeouts, network drops, and downstream `500 Internal Server Error` as client-side `404 Not Found`.
   - `RestTemplate` lacked explicit connection and read timeouts, making the service vulnerable to thread starvation if `room-service` became slow or unresponsive.
4. **User Profile IDOR in User Service**:
   - `GET /api/users/{id}` allowed any authenticated user to view the full profile and contact details of any other user.

### Corrective Actions Implemented
- **Security & Authorization Hardening**:
  - Introduced [UserPrincipal.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/UserPrincipal.java) and [SecurityUtils.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/SecurityUtils.java) across `booking-service` and `user-service`.
  - Updated `JwtAuthenticationFilter` in both services to extract and populate authenticated user identity (`userId`, `email`, `roles`) into Spring's `SecurityContext`.
  - Applied `@PreAuthorize("hasRole('ADMIN')")` on `getAllBookings()` in [BookingController.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/controller/BookingController.java).
  - Enforced server-side ownership checks (`isOwnerOrAdmin`) on `getBookingById`, `getBookingsByUserId`, `createBooking`, and `cancelBooking`.
  - Enforced profile ownership check in [UserController.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/controller/UserController.java) (`getUserById`).
- **Resilience & Timeout Configuration**:
  - Configured [RestTemplateConfig.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/config/RestTemplateConfig.java) with a 3-second connection timeout and 5-second read timeout using `SimpleClientHttpRequestFactory`.
  - Refactored `BookingService.fetchRoomDetails` to distinguish HTTP 404 (Genuine Not Found) from `ResourceAccessException` (503 Service Unavailable) and downstream 5xx errors (502 Bad Gateway).
  - Updated `GlobalExceptionHandler` across all services to properly translate Spring `AccessDeniedException` to HTTP 403 Forbidden.
- **Automated Test Infrastructure**:
  - Added test dependencies to root and module POMs.
  - Authored **80 automated unit, security, and web layer tests** covering all active modules without requiring live MySQL or network access.
  - Successfully built and tested all modules with `BUILD SUCCESS` (0 failures, 0 errors).

---

## 2. Architecture & Module Baseline

| Component | Port | Application Name | Tech / Framework | Database Schema |
|---|---|---|---|---|
| **Eureka Server** | 8761 | `eureka-server` | Spring Cloud Netflix Eureka | N/A |
| **API Gateway** | 8090 | `api-gateway` | Spring Cloud Gateway (WebFlux) | N/A |
| **User Service** | 8081 | `user-service` | Spring Boot, Spring Security, JJWT | `hospitality_user_db` |
| **Property Service** | 8082 | `property-service` | Spring Boot, Spring Data JPA | `hospitality_property_db` |
| **Room Service** | 8083 | `room-service` | Spring Boot, Spring Data JPA | `hospitality_room_db` |
| **Booking Service** | 8084 | `booking-service` | Spring Boot, Spring Data JPA, RestTemplate | `hospitality_booking_db` |
| **Notification Service** | 8085 | `notification-service` | Spring Boot, Spring Data JPA | `hospitality_notification_db` |
| **Frontend** | 5173 | `frontend` | React, Vite | N/A |

---

## 3. Detailed Audit Findings & Fixes

### A. Booking Service: BOLA / IDOR Vulnerabilities
* **Audit Finding**: In the initial code, any user with a valid JWT could call `GET /api/bookings` to inspect all bookings across all hotels, guests, and dates. Furthermore, calling `GET /api/bookings/{id}` or `PUT /api/bookings/{id}/cancel` did not verify if the booking belonged to the caller.
* **Resolution**:
  - In `BookingController.java`, added `@PreAuthorize("hasRole('ADMIN')")` to `getAllBookings()`.
  - Added `SecurityUtils.getCurrentUserId()` and `SecurityUtils.hasRole("ROLE_ADMIN")` checks to verify that regular users can only retrieve or cancel their own bookings.
  - In `createBooking()`, the request payload's `userId` must match the authenticated caller's ID unless the caller is an admin.

### B. Inter-Service Fault Tolerance: Downstream Call Masking
* **Audit Finding**: `BookingService.fetchRoomDetails()` used an untyped catch-all block:
  ```java
  try {
      ResponseEntity<RoomDTO> response = restTemplate.getForEntity(roomServiceUrl + "/" + roomId, RoomDTO.class);
      return response.getBody();
  } catch (Exception e) {
      throw new ResourceNotFoundException("Room not found with id: " + roomId);
  }
  ```
  If `room-service` experienced a network timeout, socket timeout, or 500 error, `booking-service` misleadingly informed the client that the room did not exist (404), hiding infrastructure faults.
* **Resolution**:
  ```java
  try {
      ResponseEntity<RoomDTO> response = restTemplate.getForEntity(roomServiceUrl + "/" + roomId, RoomDTO.class);
      return response.getBody();
  } catch (HttpClientErrorException e) {
      if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
          throw new ResourceNotFoundException("Room not found with id: " + roomId);
      }
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Room service client error: " + e.getMessage());
  } catch (ResourceAccessException e) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Room service is currently unreachable");
  } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to fetch room details from downstream service");
  }
  ```

### C. Concurrency & JVM Lock Limitations
* **Audit Finding**: `BookingService.java` protects room bookings using an in-memory lock:
  ```java
  private final ConcurrentHashMap<Long, Object> roomLocks = new ConcurrentHashMap<>();
  ```
* **Analysis & Review Limitation**:
  - The JVM-level lock `synchronized (lock)` protects against double-booking race conditions **only within a single JVM instance / node**.
  - If `booking-service` is horizontally scaled to multiple instances behind Eureka and Gateway, two concurrent requests routed to different instances could bypass the local in-memory lock.
  - **Mitigation & Future Recommendation**: In production, distributed locking should be implemented using Redis (Redisson) or database row-level locking (`SELECT ... FOR UPDATE` via JPA `@Lock(LockModeType.PESSIMISTIC_WRITE)`). The current date overlap logic (`b.checkInDate < :checkOutDate AND b.checkOutDate > :checkInDate`) ensures SQL-level integrity when combined with transaction isolation.

### D. CORS and Gateway Route Routing
* **Audit Finding**: The gateway configuration in [application.yml](file:///D:/KLU/SOAP/PROJECT/api-gateway/src/main/resources/application.yml) specifies explicit frontend origins: `http://localhost:5173`, `http://localhost:3000`, `http://127.0.0.1:5173`. With `allowCredentials: true`, wildcard (`*`) origin is prohibited. This meets CORS security standards.

---

## 4. Verification & Testing Evidence Summary

- **Total Active Java Tests**: 80
- **Total Test Failures**: 0
- **Total Test Errors**: 0
- **Total Skipped**: 0
- **Maven Reactor Build Time**: 1 min 08 sec (`BUILD SUCCESS`)
- **Frontend Vite Build**: `✓ 1560 modules transformed`, output generated in `frontend/dist/`.

---

## 5. Files Changed During Remediation

| Module | File | Modification Purpose |
|---|---|---|
| `root` | [pom.xml](file:///D:/KLU/SOAP/PROJECT/pom.xml) | Added test dependency management (`spring-boot-starter-test`). |
| `booking-service` | [UserPrincipal.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/UserPrincipal.java) | Created custom principal storing userId and email. |
| `booking-service` | [SecurityUtils.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/SecurityUtils.java) | Created helper for extracting authenticated user ID and roles. |
| `booking-service` | [JwtAuthenticationFilter.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/security/JwtAuthenticationFilter.java) | Injected `UserPrincipal` into Spring SecurityContext. |
| `booking-service` | [BookingController.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/controller/BookingController.java) | Added `@PreAuthorize` and ownership authorization checks. |
| `booking-service` | [BookingService.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/service/BookingService.java) | Distinguishes downstream 404, 503, and 502 errors. |
| `booking-service` | [RestTemplateConfig.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/config/RestTemplateConfig.java) | Added 3s connect and 5s read timeouts. |
| `booking-service` | [GlobalExceptionHandler.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/exception/GlobalExceptionHandler.java) | Mapped `AccessDeniedException` to 403 and `ResponseStatusException`. |
| `booking-service` | [RoomDTO.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/main/java/com/hospitality/booking/dto/RoomDTO.java) | Added all-arguments constructor. |
| `user-service` | [UserPrincipal.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/security/UserPrincipal.java) | Created custom principal storing userId and email. |
| `user-service` | [SecurityUtils.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/security/SecurityUtils.java) | Created helper for extracting authenticated user ID and roles. |
| `user-service` | [JwtAuthenticationFilter.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/security/JwtAuthenticationFilter.java) | Injected `UserPrincipal` into Spring SecurityContext. |
| `user-service` | [SecurityConfig.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/security/SecurityConfig.java) | Enabled `@EnableMethodSecurity`. |
| `user-service` | [UserController.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/controller/UserController.java) | Added profile ownership check to `getUserById`. |
| `user-service` | [GlobalExceptionHandler.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/main/java/com/hospitality/user/exception/GlobalExceptionHandler.java) | Mapped `AccessDeniedException` to 403. |
| `property-service` | [GlobalExceptionHandler.java](file:///D:/KLU/SOAP/PROJECT/property-service/src/main/java/com/hospitality/property/exception/GlobalExceptionHandler.java) | Mapped `AccessDeniedException` to 403. |
| `room-service` | [GlobalExceptionHandler.java](file:///D:/KLU/SOAP/PROJECT/room-service/src/main/java/com/hospitality/room/exception/GlobalExceptionHandler.java) | Mapped `AccessDeniedException` to 403. |
