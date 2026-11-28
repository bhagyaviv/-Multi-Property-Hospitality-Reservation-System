# GrandStay — Review 2 Rubric Checklist & Evidence Mapping

This document provides a verified mapping between the confirmed academic/technical rubrics for Review 2 and the actual implementation, tests, and runtime artifacts of the GrandStay Multi-Property Hospitality System.

> **Note on Rubric 2**: Repository search across all Markdown, text, and source files confirmed that no text or rubric specification exists for Rubric Item 2. Per review instructions, Rubric 2 is noted as **UNCONFIRMED IN REPOSITORY DOCUMENTATION** and its criteria have not been fabricated. Only confirmed rubrics (1, 3, 4, and 5) are evaluated below.

---

## Rubric Summary Table

| Rubric | Category | Verification Status | Automated Test Evidence | Core Implementation Highlights |
|---|---|---|---|---|
| **Rubric 1** | Microservice Implementation, Service Discovery & Configuration | **VERIFIED** | 80 Automated Tests across all 7 services | Eureka (:8761), Gateway (:8090), 5 dedicated backend services (:8081-:8085), isolated database schemas |
| **Rubric 2** | *Unconfirmed in repository documents* | **NOT INCLUDED** | N/A | Excluded per safety guidelines; not found in project sources |
| **Rubric 3** | JWT Authentication & Security (Individual Contribution) | **VERIFIED** | 44 Tests (`user-service`, `booking-service`, `property-service`, `room-service`) | JJWT token lifecycle, BCrypt hashing, `@PreAuthorize("hasRole('ADMIN')")`, BOLA/IDOR prevention, Owner/Admin authorization |
| **Rubric 4** | API Gateway & Service Integration | **VERIFIED** | 20 Tests (`api-gateway`, `booking-service` inter-service tests) | Route forwarding matrix, strict non-wildcard credentialed CORS, connect/read timeouts, 404 vs 503 error isolation |
| **Rubric 5** | Testing, Validation & Demonstration | **VERIFIED** | 80 Tests across 7 active modules (0 failures) + Frontend Vite build | Multi-module Maven surefire verification, full MockMvc and Mockito coverage, isolated offline execution |

---

## Detailed Evaluation by Confirmed Rubric

### Rubric 1: Microservice Implementation, Service Discovery & Configuration
* **Requirement**: System consists of decoupled, cohesive microservices with service discovery, centralized configuration, and independent database schemas.
* **Implementation Details**:
  - **Eureka Server** (`port 8761`): Active Eureka discovery server configured in [eureka-server/src/main/resources/application.properties](file:///D:/KLU/SOAP/PROJECT/eureka-server/src/main/resources/application.properties).
  - **Microservices Registration**: `user-service`, `property-service`, `room-service`, `booking-service`, and `notification-service` are configured with `spring-cloud-starter-netflix-eureka-client` and register using their lowercase service IDs.
  - **Schema Isolation**: Each business service defines its own isolated MySQL database schema:
    - `hospitality_user_db` (Port 8081)
    - `hospitality_property_db` (Port 8082)
    - `hospitality_room_db` (Port 8083)
    - `hospitality_booking_db` (Port 8084)
    - `hospitality_notification_db` (Port 8085)
* **Evidence & Tests**:
  - `EurekaServerApplicationTest.java`: Context startup verified.
  - Multi-module reactor builds clean: `hospitality-system` parent orchestrates all 7 submodules.
* **Demonstration for Evaluator**:
  - Show `eureka-server` dashboard at `http://localhost:8761` listing all 5 microservices as `UP (1)`.
  - Show separate database configurations in respective `application.properties`.

---

### Rubric 3: JWT Authentication & Security (Special Focus — Individual Contribution)
* **Requirement**: Secure user registration, authentication, password storage, JWT issuance, token tampering protection, role-based access control, and endpoint authorization.
* **Implementation Details**:
  - **BCrypt Hashing**: Passwords hashed using `BCryptPasswordEncoder` prior to persistence; cleartext passwords never stored.
  - **Safe DTOs**: Password hashes are strictly excluded from all `UserDTO` and `AuthResponse` payloads.
  - **JJWT Token Lifecycle**: Tokens generated with 24-hour expiration, subject (`email`), and custom claims (`userId`, `role`).
  - **Tampering & Expiration Enforcement**: `JwtUtils.java` validates tokens and rejects expired, malformed, or tampered tokens with invalid cryptographic signatures.
  - **Role-Based Access Control (RBAC)**:
    - `ROLE_ADMIN`: Allowed full CRUD over properties and rooms, allowed global viewing of all reservations (`GET /api/bookings`).
    - `ROLE_USER`: Allowed viewing public properties and rooms; can only view and cancel their own bookings.
  - **BOLA / IDOR Elimination**:
    - `BookingController.java` prevents users from creating bookings under another user's ID.
    - `BookingController.java` prevents guests from retrieving or cancelling another guest's booking.
    - `UserController.java` prevents non-admins from inspecting other user profiles.
* **Evidence & Tests**:
  - [JwtUtilsTest.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/test/java/com/hospitality/user/security/JwtUtilsTest.java): 5 tests verifying token generation, claim extraction, tampering rejection, and expiration rejection.
  - [UserServiceTest.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/test/java/com/hospitality/user/service/UserServiceTest.java): 8 tests verifying registration, login, duplicate email rejection, invalid password rejection, and password hash isolation.
  - [UserControllerTest.java](file:///D:/KLU/SOAP/PROJECT/user-service/src/test/java/com/hospitality/user/controller/UserControllerTest.java): 7 tests verifying endpoint security and IDOR prevention (403 when requesting other users).
  - [BookingControllerTest.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/test/java/com/hospitality/booking/controller/BookingControllerTest.java): 9 tests verifying `@PreAuthorize("hasRole('ADMIN')")` on `getAllBookings()`, owner-only booking cancellation, and prevention of cross-user booking creation.
* **Demonstration for Evaluator**:
  - Register new user and log in to receive Bearer token.
  - Demonstrate that accessing `GET /api/bookings` with a `USER` token returns **403 Forbidden**.
  - Demonstrate that attempting to query `GET /api/bookings/{id}` for a booking belonging to another user returns **403 Forbidden**.
  - Demonstrate that modifying token payload causes signature verification failure resulting in **401 Unauthorized**.

---

### Rubric 4: API Gateway & Service Integration
* **Requirement**: Centralized routing, service discovery integration, load balancing, CORS enforcement, and resilient inter-service communication.
* **Implementation Details**:
  - **Spring Cloud Gateway**: Routes traffic from `:8090` to downstream microservices via Eureka discovery identifiers (`lb://user-service`, `lb://property-service`, `lb://room-service`, `lb://booking-service`, `lb://notification-service`).
  - **Strict CORS Policy**: Configured in [api-gateway/src/main/resources/application.yml](file:///D:/KLU/SOAP/PROJECT/api-gateway/src/main/resources/application.yml) allowing specific frontend origins (`http://localhost:5173`, `http://localhost:3000`) with `allowCredentials: true` without using wildcards.
  - **Inter-Service Resilience in Booking Service**:
    - Configured connect timeout (3000ms) and read timeout (5000ms) on `RestTemplate`.
    - Differentiates genuine `404 Not Found` from downstream server failure (`502 Bad Gateway`) and connection timeouts (`503 Service Unavailable`).
* **Evidence & Tests**:
  - [GatewayHomeControllerTest.java](file:///D:/KLU/SOAP/PROJECT/api-gateway/src/test/java/com/hospitality/gateway/controller/GatewayHomeControllerTest.java): Validates gateway operational status and active route configurations.
  - [BookingServiceTest.java](file:///D:/KLU/SOAP/PROJECT/booking-service/src/test/java/com/hospitality/booking/service/BookingServiceTest.java): Validates downstream error handling when room-service is unavailable (503) vs not found (404).
* **Demonstration for Evaluator**:
  - Access gateway landing dashboard at `http://localhost:8090/`.
  - Issue requests through gateway port 8090 and demonstrate transparent routing to services on ports 8081-8085.

---

### Rubric 5: Testing, Validation & Demonstration
* **Requirement**: Automated unit, integration, and security testing across active modules, clean compilation, and a demonstrable end-to-end user workflow.
* **Implementation Details**:
  - Replaced 0-test state with **80 deterministic, isolated unit and web layer tests**.
  - All tests execute in memory without external database or network dependencies.
  - Frontend bundle compiled and verified using Vite.
* **Evidence & Tests**:
  - Maven multi-module reactor execution: `BUILD SUCCESS` across all 7 microservices in `01:08 min`.
  - Zero test failures, zero test errors, zero skipped tests.
  - Frontend build verified: `1560 modules transformed` into production assets in `frontend/dist/`.
* **Demonstration for Evaluator**:
  - Run the Maven test suite command.
  - Walk through the automated test outputs for security and business logic.
