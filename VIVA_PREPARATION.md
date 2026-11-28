# GrandStay — Review 3 Individual Viva Preparation

1. **Microservices & Service Discovery:**
   - Each domain owns its own database schema (`hospitality_user_db`, `hospitality_property_db`, `hospitality_room_db`, `hospitality_booking_db`, `hospitality_notification_db`) — database-per-service pattern.
   - Eureka (`8761`) handles dynamic service registration; API Gateway (`8090`) and `@LoadBalanced RestTemplate` resolve `lb://service-name`.
   - External HTTP calls (Gemini API) use a separate non-`@LoadBalanced` `RestTemplate` (`@Qualifier("externalRestTemplate")`) so Ribbon/Spring Cloud LoadBalancer does not treat `generativelanguage.googleapis.com` as a Eureka service ID.

2. **JWT Security & Ownership:**
   - `user-service` signs HS256 JWTs with `userId`, `role`, and `sub` (email).
   - Every downstream service validates the token independently (`JwtAuthenticationFilter`), returning `401 Unauthorized` for missing/expired/tampered tokens and `403 Forbidden` for cross-user or non-admin access.

3. **Double-Booking Prevention & Payment Countdown:**
   - Overlapping date check: `checkIn < existingCheckOut AND checkOut > existingCheckIn` across `CONFIRMED` and active `PENDING_PAYMENT` bookings.
   - `BookingService` expires overdue `PENDING_PAYMENT` holds via `@Scheduled` task and on-demand before availability checks, releasing room inventory automatically.

4. **AI Grounding & Safety:**
   - `ai-recommendation-service` never trusts LLM-invented prices or availability; it queries live `property-service`, `room-service`, and `booking-service/api/bookings/availability/batch`.
   - When `GEMINI_API_KEY` is absent or Gemini fails/times out, `DeterministicQueryParser` + `RecommendationEngineService` provide 100% functional `DETERMINISTIC_FALLBACK` recommendations.
   - `RateLimiterService` (20 req/min/user) and `PromptSafetyGuard` protect against abuse and prompt injection.

5. **Docker, Terraform & CI/CD:**
   - Multi-stage Dockerfiles minimize image size (Maven build stage -> JRE 21 Alpine runtime with non-root `appuser`).
   - Externalized env vars (`DB_HOST`, `EUREKA_URL`, `VITE_API_BASE_URL`) allow the same code to run on `localhost`, Docker Compose, or AWS.
   - Terraform provisions VPC, subnets, Security Groups, ECR, EC2 Docker host, and optional RDS MySQL reproducibly.
