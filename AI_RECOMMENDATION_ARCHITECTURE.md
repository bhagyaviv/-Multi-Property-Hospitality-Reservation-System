# GrandStay AI Travel & Hotel Recommendation Assistant — Architecture

## 1. Overview
The **GrandStay AI Travel & Hotel Recommendation Assistant** is a dedicated Spring Boot 3.2.5 / Java 21 microservice (`ai-recommendation-service`) integrated into the existing GrandStay microservices ecosystem.

- **Service Name:** `ai-recommendation-service`
- **Port:** `8086`
- **Service Discovery:** Registers with Eureka (`http://localhost:8761/eureka/`)
- **API Gateway Route:** `/api/ai/**` -> `lb://ai-recommendation-service` (`http://localhost:8090/api/ai/**`)
- **Security:** Stateless JWT authentication using the shared `JWT_SECRET` and Spring Security (`401 Unauthorized` on missing/expired/tampered tokens)

## 2. Grounded Data Flow
The assistant **never invents prices, amenities, capacities, or availability**. Every recommendation is grounded in live backend data:

1. **Client Request** -> React `AiAssistant.jsx` sends user query + optional structured filters (`location`, `checkInDate`, `checkOutDate`, `guests`, `maxBudget`, `amenities`) with `Authorization: Bearer <jwt>` to API Gateway (`:8090`).
2. **Gateway & Auth** -> `api-gateway` routes `/api/ai/**` to `ai-recommendation-service`; `JwtAuthenticationFilter` validates the JWT signature and expiration.
3. **Rate Limiting & Safety** -> `RateLimiterService` enforces per-user sliding-window limits (`AI_RATE_LIMIT_PER_MINUTE`, default `20/min`); `PromptSafetyGuard` sanitizes input and blocks prompt-injection attempts.
4. **Preference Extraction** -> `DeterministicQueryParser` extracts location, budget (`minBudget`/`maxBudget`), ISO dates, guest count, room count, amenities, preference type, and comparison intent. If `GEMINI_API_KEY` is configured, `GeminiClientService` optionally enriches extracted preferences using a dedicated non-`@LoadBalanced` `RestTemplate` (`externalRestTemplate`).
5. **Live Catalog & Availability Verification** -> `BackendCatalogClient` uses `@LoadBalanced` `RestTemplate` (`loadBalancedRestTemplate`) to query:
   - `GET http://property-service/api/properties`
   - `GET http://room-service/api/rooms`
   - `POST http://booking-service/api/bookings/availability/batch` (when dates are provided)
6. **Transparent Ranking & Filtering** -> `RecommendationEngineService`:
   - Excludes rooms with `availabilityStatus != AVAILABLE` (`BOOKED`, `MAINTENANCE`)
   - Excludes rooms with overlapping active/pending bookings for requested dates
   - Applies hard filters for location, capacity, and budget
   - Computes a transparent `0-100` `matchScore` with explicit `matchReasons`
   - If `booking-service` is unreachable, sets `availabilityVerified = false` and emits an explicit warning.
7. **Booking Handoff (No Auto-Booking)** -> Clicking **Select & Book** in `AiAssistant.jsx` populates `BookingModal.jsx` with the verified room and dates so the customer explicitly reviews and submits the booking and payment countdown themselves.

## 3. Resilience & AI Provider Strategy
- **Configurable Gemini Integration:** Configured solely via environment variables (`GEMINI_API_KEY`, `GEMINI_MODEL`, `AI_GEMINI_ENABLED`, `AI_TIMEOUT_MS`). No API key is ever hardcoded or committed.
- **Graceful Fallback:** When `GEMINI_API_KEY` is unset, or if Gemini times out / returns malformed JSON, the service automatically operates in `DETERMINISTIC_FALLBACK` mode using `DeterministicQueryParser` and grounded deterministic explanations.
