# GrandStay — Review 3 Rubric 3 Audit: Code Quality, Testing & Validation

**Project Path:** `D:\KLU\SOAP\PROJECT`  
**Audit Date:** 2026-11-29  
**Rubric Evaluated:** Rubric 3 — Code Quality, Testing and Validation  
**Final Assessment:** **Level 5 / 5** (verified with Maven, JaCoCo, Vitest, Vite build, and live Docker E2E suite)

---

## 1. Code Quality, Modularity & Validation Audit
- **Layered Modularity:** All 6 domain microservices (`user-service`, `property-service`, `room-service`, `booking-service`, `notification-service`, `ai-recommendation-service`) separate `controller`, `service`, `repository`, `entity`, `dto`, `security`, and `exception` packages cleanly.
- **Input Validation:** Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Email`, `@Size`, `@NotEmpty`) enforced at controller boundaries across all services (`RegisterRequest`, `LoginRequest`, `ForgotPasswordRequest`, `ResetPasswordRequest`, `PropertyRequest`, `RoomRequest`, `BookingRequest`, `AiChatRequest`, `CompareRequest`).
- **Centralized Exception Handling:** `@RestControllerAdvice` (`GlobalExceptionHandler`) in every domain service maps domain exceptions consistently to `400`, `401`, `402`, `403`, `404`, `409`, `410`, `429`, and `500` JSON payloads without leaking stack traces.
- **Shared Patterns:** Consistent stateless HS256 JWT validation filter (`JwtAuthenticationFilter` + `JwtUtils`) across all services; externalized `RestTemplate` timeouts (`connectTimeout = 5s`, `readTimeout = 10-15s`).
- **Non-blocking Minor Duplication Note:** Each microservice carries its own `JwtUtils`/`JwtAuthenticationFilter` and `RootController` rather than a shared Maven `common-security` module so each service builds and deploys independently.

---

## 2. JaCoCo Code Coverage Report (After Meaningful Test Additions)

Executed via `mvn test` (`jacoco-maven-plugin:0.8.12`) across all **9 Maven modules** (`BUILD SUCCESS`, `0` failures, `0` errors, `0` skipped):

| Module | Line Coverage | Branch Coverage | Uncovered Non-DTO/Config Classes |
|---|---|---|---|
| `notification-service` | **85.3%** (`383/449`) | **56.1%** (`64/114`) | `RootController` (static HTML page) |
| `ai-recommendation-service` | **81.7%** (`835/1022`) | **51.6%** (`291/564`) | `RootController`, `RestTemplateConfig` |
| `user-service` | **75.9%** (`356/469`) | **58.5%** (`55/94`) | `RootController`, `RestTemplateConfig` |
| `room-service` | **75.5%** (`203/269`) | **59.4%** (`19/32`) | `RootController` |
| `property-service` | **68.6%** (`142/207`) | **55.6%** (`10/18`) | `RootController` |
| `booking-service` | **68.4%** (`534/781`) | **48.2%** (`110/228`) | `RootController`, `RestTemplateConfig` (`BookingJwtAuthenticationFilterTest` covers `JwtAuthenticationFilter`) |
| `api-gateway` | **50.0%** (`3/6`) | N/A (`0/0`) | YAML-configured Spring Cloud Gateway routes |
| `eureka-server` | **33.3%** (`1/3`) | N/A (`0/0`) | Spring Boot Eureka bootstrap (`EurekaServerApplicationTest`) |

---

## 3. Domain-Specific Test Coverage Verification

| Critical Flow | Automated Test Evidence |
|---|---|
| **Authentication & RBAC** | `UserControllerTest`, `UserServiceTest`, `JwtUtilsTest` (`user-service`); `PropertyJwtSecurityTest` (`401`/`403`/`201`); `RoomJwtSecurityTest` (`401`/`403`/`201`); `BookingJwtUtilsTest` |
| **Booking Concurrency & Double-Booking** | `BookingServiceTest` (concurrent 2-thread `CountDownLatch` test + adjacent dates + overlap rejection); live `409 Conflict` test in `test-e2e.ps1` |
| **Payment Countdown & Auto-Expiry** | `BookingServiceTest` & `BookingControllerTest` (`410 Gone` expired, `402` simulated failure, scheduled expiry & room release); live `402` -> `200 CONFIRMED` in `test-e2e.ps1` |
| **Notifications & Gmail SMTP** | `NotificationControllerTest`, `NotificationServiceTest`, `EmailServiceTest` (SMTP `SENT`, `FAILED` preservation, duplicate prevention, `SKIPPED` when unconfigured) |
| **AI Recommendation Assistant** | `AiRecommendationControllerTest` (`401`/`400`/`429`/`200`), `DeterministicQueryParserTest`, `RecommendationEngineServiceTest`, `RateLimiterServiceTest`, `GeminiClientServiceTest`, `BackendCatalogClientTest` |
| **Forgot & Reset Password** | `PasswordResetServiceTest`, `AuthControllerTest` (pre-reset JWT rejection, rate limit `429`, SHA-256 hash, 15-min expiry, single-use, BCrypt update), `PasswordResetEmailTest`, `PasswordReset.test.jsx` |

---

## 4. Fixes & Meaningful Tests Added During Rubric 3 Audit

1. Added `BackendCatalogClientTest.java` (`ai-recommendation-service`) with `MockRestServiceServer` covering live property/room/batch-availability HTTP calls and error fallback.
2. Added `PropertyJwtSecurityTest.java` (`property-service`) testing `JwtUtils` and `@WebMvcTest` RBAC (`401` missing JWT, `403` `USER`, `201` `ADMIN`).
3. Added `RoomJwtSecurityTest.java` (`room-service`) testing `JwtUtils` and `@WebMvcTest` RBAC (`401`/`403`/`201`).
4. Added `BookingJwtUtilsTest.java` (`booking-service`) testing valid, expired, and tampered JWT validation and claim extraction.
5. Updated `test-e2e.ps1` to auto-register `usera@hospitality.com` and `userb@hospitality.com` when absent so the E2E suite runs idempotently against fresh Docker MySQL databases.

---

## 5. Final Verification Run Results
- **Maven (`mvn test` across all 9 modules):** `BUILD SUCCESS` (`151` tests run, `0` failures, `0` errors, `0` skipped)
- **Frontend Unit Tests (`npm test` via Vitest):** `7` test files, `10` tests passed (`AuthContext.test.jsx`, `Login.test.jsx`, `MyBookings.test.jsx`, `AdminDashboard.test.jsx`, `BookingModal.test.jsx`, `AiAssistant.test.jsx`, `PasswordReset.test.jsx`)
- **Frontend Production Build (`npm run build`):** `vite build` succeeded cleanly (`dist/assets/index-DcF_vTeK.js`)
- **Live E2E Acceptance Suite (`.\test-e2e.ps1` against Docker Gateway `:8090`):** `ALL END-TO-END ACCEPTANCE TESTS PASSED!` (12 steps including Forgot/Reset Password validation and Admin booking cancellation)
