# GrandStay — Review 3 Initial Audit & Level 5 Implementation Plan

**Project Path:** `D:\KLU\SOAP\PROJECT`  
**GitHub Repository:** `https://github.com/bhagyaviv/-Multi-Property-Hospitality-Reservation-System.git`  
**Audit Date:** 2026-11-28  
**Current HEAD Commit:** `363c8c0` (`main`, ahead of Review 2 commit `5b02506` with initial AI Recommendation Assistant implementation)  
**Mode:** Audit Only (no application code, infrastructure files, or Git history modified)

---

## 1. Executive Summary & Rubric Scores

| # | Review 3 Rubric | Current Level | Target Level | Key Summary |
|---|---|---|---|---|
| 1 | **Complete Project Implementation and Functionality** | **4 / 5** | **5 / 5** | All 8 Java services + React frontend + 5 MySQL schemas work locally; needs env-configurable `VITE_API_BASE_URL` & `EUREKA_URL` and cleanup of legacy root folders/build artifacts. |
| 2 | **New Feature Development and Integration (AI Assistant)** | **4 / 5** | **5 / 5** | `ai-recommendation-service` (`:8086`) + `AiAssistant.jsx` implemented in `363c8c0`; needs live Gemini key verification, `GatewayHomeController` route listing, and E2E script coverage. |
| 3 | **Code Quality, Testing and Validation** | **4 / 5** | **5 / 5** | All 9 Maven modules pass `mvn test` and `npm run build` succeeds; missing frontend automated tests (Vitest), JaCoCo coverage reporting, and `GeminiClientService` HTTP mock tests. |
| 4 | **Cloud Deployment and Infrastructure** | **1 / 5** | **5 / 5** | **0 Dockerfiles, 0 `docker-compose.yml`, 0 Terraform `.tf` files, 0 CI/CD workflows.** System currently runs only on `localhost` via PowerShell scripts. |
| 5 | **Technical Demonstration, GitHub and Individual Viva** | **3 / 5** | **5 / 5** | Detailed Review 2 & AI docs exist, but `.gitignore` lacks `target/`/`logs/`/`dist/`, `README.md` is outdated, and cloud/viva deployment docs are missing. |

---

## 2. Rubric-by-Rubric Detailed Evaluation

### Rubric 1: Complete Project Implementation and Functionality — **Level 4 / 5**
- **Evidence from Actual Code:**
  - **8 Spring Boot 3.2.5 / Java 21 Services:**
    - `eureka-server` (`:8761`) — Service discovery registry
    - `api-gateway` (`:8090`) — Spring Cloud Gateway routing `/api/users/**`, `/api/properties/**`, `/api/rooms/**`, `/api/bookings/**`, `/api/notifications/**`, `/api/ai/**` + global CORS
    - `user-service` (`:8081`, `hospitality_user_db`) — Registration, BCrypt hashing, JWT generation, RBAC (`CUSTOMER`, `ADMIN`)
    - `property-service` (`:8082`, `hospitality_property_db`) — Multi-property CRUD & search
    - `room-service` (`:8083`, `hospitality_room_db`) — Room inventory & status (`AVAILABLE`, `BOOKED`, `MAINTENANCE`)
    - `booking-service` (`:8084`, `hospitality_booking_db`) — Booking creation, pessimistic/transactional overlap checks, 409 Conflict prevention, payment countdown (`PENDING_PAYMENT` -> `CONFIRMED`/`EXPIRED`), scheduled room release, batch date availability API
    - `notification-service` (`:8085`, `hospitality_notification_db`) — JWT-secured user notifications + Gmail SMTP booking confirmation emails with `EmailLog` duplicate prevention (`SENT`/`FAILED`/`SKIPPED`)
    - `ai-recommendation-service` (`:8086`) — Grounded hotel/room recommendation & comparison service
  - **Frontend (`frontend/`, Vite 5 + React 18):** Complete customer and admin portals (`Home`, `PropertyList`, `PropertyDetails`, `RoomList`, `BookingModal`, `MyBookings`, `Notifications`, `AdminDashboard`, `AiAssistant`, `Login`, `Register`).
- **Missing / Gaps for Level 5:**
  1. `frontend/src/services/api.js` hardcodes `const API_BASE_URL = 'http://localhost:8090';` — must use `import.meta.env.VITE_API_BASE_URL || 'http://localhost:8090'` for Docker/cloud deployment.
  2. Service `application.properties` / `application.yml` files hardcode `http://localhost:8761/eureka/` and `localhost:3306` without `${EUREKA_URL:...}` / `${DB_HOST:localhost}` overrides needed for containers and cloud RDS.
  3. Legacy folders/files (`EurekaServer/`, `MS1.2/`, `junit-demo/`, `err.txt`, `out.txt`, `eureka.log`, `eureka_err.log`) clutter the workspace.

### Rubric 2: New Feature Development and Integration (AI Recommendation Assistant) — **Level 4 / 5**
- **Audit Finding:** The AI Recommendation Assistant **has already been implemented** in commit `363c8c0`:
  - `ai-recommendation-service`: `AiRecommendationController`, `RecommendationEngineService`, `DeterministicQueryParser`, `GeminiClientService`, `BackendCatalogClient`, `RateLimiterService`, `PromptSafetyGuard`, `JwtAuthenticationFilter`.
  - `booking-service`: `GET /api/bookings/availability` and `POST /api/bookings/availability/batch` in `BookingController` & `BookingService`.
  - `api-gateway`: `/api/ai/**` route in `api-gateway/src/main/resources/application.yml`.
  - `frontend`: `AiAssistant.jsx`, `Navbar.jsx` button, `App.jsx` routing, `BookingModal.jsx` date prefill (`initialCheckIn`, `initialCheckOut`), `aiAPI` in `api.js`.
  - Verified working live through `http://localhost:8090/api/ai/status`, `/api/ai/chat`, `/api/ai/compare`, and `401` missing-JWT enforcement in `DETERMINISTIC_FALLBACK` mode.
- **Missing / Gaps for Level 5:**
  1. **Gemini API Key & Live LLM Verification:** `GEMINI_API_KEY` is not yet configured in `.env`, so live Gemini mode (`GEMINI` vs `DETERMINISTIC_FALLBACK`) has not been demonstrated live (only via fallback).
  2. **Gateway Status Page:** `GatewayHomeController.java` and `GatewayHomeControllerTest.java` do not yet display `/api/ai/**` in the HTML status dashboard.
  3. **E2E Script Coverage:** `test-e2e.ps1` does not yet include automated assertions for `/api/ai/chat` and `/api/ai/compare`.
  4. **Unit Tests for `GeminiClientService`:** No `MockRestServiceServer` test verifying Gemini JSON extraction, code-fence stripping, HTTP 500/timeout fallback, and grounded summary generation.

### Rubric 3: Code Quality, Testing and Validation — **Level 4 / 5**
- **Evidence from Actual Code:**
  - All 9 Maven modules pass `mvn test` (`0` failures, `0` errors, `0` skipped):
    - `eureka-server`: `EurekaServerApplicationTest`
    - `api-gateway`: `GatewayHomeControllerTest`
    - `user-service`: `UserControllerTest`, `UserServiceTest`, `JwtUtilsTest`
    - `property-service`: `PropertyControllerTest`, `PropertyServiceTest`
    - `room-service`: `RoomControllerTest`, `RoomServiceTest`
    - `booking-service`: `BookingControllerTest`, `BookingServiceTest` (includes concurrency, expiry, email failure preservation, duplicate prevention, and batch availability)
    - `notification-service`: `NotificationControllerTest`, `NotificationServiceTest`, `EmailServiceTest`, `JwtUtilsTest`
    - `ai-recommendation-service`: `AiRecommendationControllerTest`, `DeterministicQueryParserTest`, `RateLimiterServiceTest`, `RecommendationEngineServiceTest` (11 tests)
  - `npm run build` in `frontend/` succeeds cleanly.
- **Missing / Gaps for Level 5:**
  1. **Zero Frontend Tests:** `frontend/package.json` has no `test` script and `frontend/src/` has 0 `*.test.*` / `*.spec.*` files. Need Vitest + React Testing Library tests for `AiAssistant`, `BookingModal`, and `api.js`.
  2. **No Code Coverage Tooling:** Root `pom.xml` has no JaCoCo plugin to measure and enforce backend coverage.
  3. **No `GeminiClientServiceTest`:** External AI HTTP client behavior (success, timeout, malformed JSON) is not directly unit-tested with `MockRestServiceServer`.
  4. **No Automated CI Validation:** No GitHub Actions workflow runs `mvn test` and `npm run build` automatically.

### Rubric 4: Cloud Deployment and Infrastructure — **Level 1 / 5**
- **Evidence from Actual Code:**
  - Searched entire repository for `*Dockerfile*`, `*docker-compose*`, `*.tf`, `*.tfvars`, and CI/CD `*.yml`/`*.yaml` outside `postman/` and `api-gateway`: **none exist**.
  - `database-init.sql` initializes the 5 MySQL schemas manually on `localhost`.
  - Services rely on `run-all.ps1` / `start-all-services.ps1` using local Windows paths (`D:\KLU\SOAP\PROJECT`).
- **Missing / Gaps for Level 5:**
  1. **Dockerfiles:** Multi-stage `Dockerfile` for each of the 8 Spring Boot microservices + Nginx `Dockerfile` for the React Vite frontend.
  2. **Docker Compose:** `docker-compose.yml` + `.env.example` orchestrating MySQL 8 (auto-running `database-init.sql`), Eureka, API Gateway, all 6 domain services, and Frontend on an isolated Docker network with healthchecks.
  3. **Terraform IaC (`terraform/`):** Reproducible AWS infrastructure (`main.tf`, `variables.tf`, `outputs.tf`, `terraform.tfvars.example`) with VPC/subnets/security groups, ECR or EC2/ECS compute, RDS MySQL (or containerized MySQL for zero-extra-cost student demo), ALB/HTTPS readiness, and S3/CloudFront or Nginx frontend hosting.
  4. **CI/CD (`/.github/workflows/ci-cd.yml`):** Automated Maven test, frontend build, Docker build validation, and Terraform `fmt`/`validate` checks.
  5. **Health Checks & Logging:** Standardized Spring Boot Actuator `/actuator/health` endpoints across all services for Docker/ALB health probes.

### Rubric 5: Technical Demonstration, GitHub and Individual Viva — **Level 3 / 5**
- **Evidence from Actual Code:**
  - GitHub `origin/main` is active and synced at `363c8c0`.
  - Existing docs: `README.md`, `REVIEW2_AUDIT.md`, `REVIEW2_DEMO_GUIDE.md`, `AI_RECOMMENDATION_ARCHITECTURE.md`, `AI_RECOMMENDATION_API.md`, `AI_RECOMMENDATION_DEMO.md`, `review2-evidence/`.
- **Missing / Gaps for Level 5:**
  1. **`.gitignore` Incomplete:** Only ignores `.metadata/`, `.env`, `.env.*`, `*.env`. Does **not** ignore `target/`, `node_modules/`, `frontend/dist/`, `logs/`, `*.log`, `.settings/`, `.project`, `.classpath`, causing heavy clutter in `git status`.
  2. **`README.md` Outdated:** Still describes only 5 domain services and 5 schemas without `ai-recommendation-service`, Review 2 countdown/email confirmation, Docker Compose, Terraform, or CI/CD.
  3. **Missing Cloud & Review 3 Docs:** Need `CLOUD_DEPLOYMENT.md`, `REVIEW3_DEMO_GUIDE.md`, and `VIVA_PREPARATION.md`.

---

## 3. Proposed Implementation Order (After User Approval)

1. **Repository Hygiene & Config Externalization:**
   - Update `.gitignore` (ignore `target/`, `node_modules/`, `frontend/dist/`, `logs/`, `*.log`, IDE metadata).
   - Externalize `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `EUREKA_URL`, and `VITE_API_BASE_URL` across all services and `frontend/src/services/api.js` (keeping `localhost` defaults so local runs never break).
   - Add Spring Boot Actuator (`spring-boot-starter-actuator`) `/actuator/health` across services for container/cloud health probes.
2. **Containerization (`Dockerfile` + `docker-compose.yml`):**
   - Create multi-stage `Dockerfile`s for all 8 Java services + `frontend/Dockerfile` (Vite build + Nginx reverse-proxy/SPA).
   - Create `docker-compose.yml` and `.env.example`, and verify full local Docker Compose startup & E2E flow.
3. **AI Assistant Level 5 Polish & Testing:**
   - Update `GatewayHomeController` + `GatewayHomeControllerTest` to list `/api/ai/**`.
   - Add `GeminiClientServiceTest` (`MockRestServiceServer`), JaCoCo coverage plugin in `pom.xml`, and Vitest frontend tests (`AiAssistant.test.jsx`, `BookingModal.test.jsx`).
   - Extend `test-e2e.ps1` with `/api/ai/chat` and `/api/ai/compare` assertions.
4. **Terraform IaC & GitHub Actions CI/CD:**
   - Create `terraform/` (AWS architecture with `fmt`/`validate`/`plan` verification — **no `apply` without explicit user confirmation**).
   - Create `.github/workflows/ci.yml` running `mvn test`, `npm test`, `npm run build`, Docker image builds, and `terraform validate`.
5. **Documentation & Viva Readiness:**
   - Update `README.md`, create `CLOUD_DEPLOYMENT.md`, `REVIEW3_DEMO_GUIDE.md`, and `VIVA_PREPARATION.md`.
   - Run full Maven, frontend, Docker, and Git checks, then commit and push cleanly.

---

## 4. Proposed AI Feature Architecture (Current + Level 5 Hardening)

```
[React AiAssistant.jsx] --(JWT + Query/Filters)--> [API Gateway :8090 (/api/ai/**)]
                                                            |
                                                            v
                                            [ai-recommendation-service :8086]
                                              |-- JwtAuthenticationFilter (401)
                                              |-- RateLimiterService (429)
                                              |-- PromptSafetyGuard (Injection Filter)
                                              |-- DeterministicQueryParser / GeminiClientService
                                              |-- BackendCatalogClient (@LoadBalanced RestTemplate)
                                                    |-- GET property-service/api/properties
                                                    |-- GET room-service/api/rooms
                                                    |-- POST booking-service/api/bookings/availability/batch
```
- **Grounding Guarantee:** Prices, capacities, room types, and availability come strictly from live backend services; `GEMINI_API_KEY` only enriches NLP extraction and summarizes verified results, with automatic `DETERMINISTIC_FALLBACK` on missing key or error.
- **No Auto-Booking:** `Select & Book` pre-fills `BookingModal.jsx`; the customer must explicitly confirm booking and complete payment.

---

## 5. Proposed Cloud Architecture (AWS Primary, Azure Alternative)

- **Recommended Practical AWS Architecture (for University Review 3 & Production Readiness):**
  - **Compute:** Amazon ECS Fargate (or cost-optimized EC2 `t3.small`/`t3.medium` running Docker Compose for student demos) inside a VPC with public/private subnets.
  - **Container Registry:** Amazon ECR repositories for all 9 images (8 backend + 1 frontend).
  - **Database:** Amazon RDS for MySQL 8.0 (`db.t3.micro` / `db.t4g.micro`) hosting the 5 isolated schemas (`hospitality_*_db`) with Security Group restricted to backend containers only.
  - **Edge & HTTPS:** Application Load Balancer (ALB) with AWS Certificate Manager (ACM) TLS termination routing `/api/**` to `api-gateway:8090` and `/` to the React frontend (or S3 + CloudFront for static frontend).
  - **Secrets & Logs:** AWS Secrets Manager / SSM Parameter Store for `JWT_SECRET`, `DB_PASSWORD`, `MAIL_PASSWORD`, `GEMINI_API_KEY`; CloudWatch Logs for all containers.
  - **Azure Alternative:** Azure Container Apps + Azure Database for MySQL Flexible Server + Azure Container Registry + Azure Static Web Apps (viable if student credits are on Azure).

---

## 6. Deployment Cost Considerations (No Resources Created Yet)

> **Important:** Do **not** assume AWS Free Tier eligibility (account age and regional limits vary). Do **not** run `terraform apply` without explicit user confirmation.

| AWS Resource | Estimated Monthly Cost (On-Demand, `us-east-1` / `ap-south-1` approx.) | Cost-Saving Option for Demo |
|---|---|---|
| RDS MySQL (`db.t3.micro` / `db.t4g.micro`, Single-AZ, 20 GB) | ~\$12–\$16 / month (if outside Free Tier) | Run MySQL container on single EC2 instance or destroy immediately after demo via `terraform destroy` |
| ECS Fargate (9 small tasks) | ~\$35–\$60 / month if left running 24/7 | Use single EC2 `t3.medium` (~\$30/mo, ~\$0.04/hr) with Docker Compose, or stop/destroy after evaluation |
| Application Load Balancer (ALB) | ~\$16–\$22 / month + LCU | Optional for EC2+Nginx+Let's Encrypt demo |
| NAT Gateway (if private subnets used) | ~\$32 / month + data | Avoid NAT Gateway in student demo by using public subnet + strict Security Groups / RDS private access |
| S3 + CloudFront (Frontend) | ~\$0–\$2 / month | Very low cost for static SPA |
| **Total (Demo-Optimized, Destroyed After Review)** | **< \$2–\$5 for a few days of demo** | Always run `terraform destroy` after faculty review |

---

## 7. Testing Plan for Level 5

1. **Backend Unit & Integration Tests (`mvn test` + JaCoCo):**
   - Retain all passing tests across all 9 modules.
   - Add `GeminiClientServiceTest` (`MockRestServiceServer` for valid JSON, markdown-fenced JSON, timeout/5xx fallback).
   - Add `/api/ai/**` assertion in `GatewayHomeControllerTest`.
   - Configure `jacoco-maven-plugin` in root `pom.xml`.
2. **Frontend Automated Tests (Vitest + React Testing Library):**
   - Add `vitest`, `@testing-library/react`, `@testing-library/jest-dom`, `jsdom` to `frontend/package.json`.
   - Test `AiAssistant.jsx` (prompt submission, recommendation rendering, comparison table, `Select & Book` handoff) and `BookingModal.jsx` (countdown timer, prefilled dates).
3. **Container & E2E Validation:**
   - `docker compose build` & `docker compose up -d` healthcheck verification.
   - Extended `test-e2e.ps1` covering Auth -> Properties -> Rooms -> AI Chat/Compare -> Booking -> Payment Countdown -> Email Confirmation -> Cancellation.

---

## 8. Individual Viva Preparation Topics

1. **Microservices & Service Discovery:** Why Eureka is used, how `lb://service-name` works in Spring Cloud Gateway and `@LoadBalanced RestTemplate`, and why external APIs (Gemini) must use a non-`@LoadBalanced` `RestTemplate`.
2. **JWT & Zero-Trust Security:** Stateless HS256 JWT validation in every microservice, `401` vs `403`, ownership checks (`userId` from `SecurityContextHolder` vs path/body), and why `booking-service` resolves user email from trusted backend data.
3. **Concurrency & Double-Booking Prevention:** How overlapping date checks (`checkIn < existingCheckOut && checkOut > existingCheckIn`), `PENDING_PAYMENT` holds, pessimistic locking/transactions, and scheduled expiry prevent race conditions.
4. **AI Grounding & Safety:** How `ai-recommendation-service` prevents hallucinated prices/availability, how `DETERMINISTIC_FALLBACK` works when Gemini is unavailable, rate limiting, and prompt-injection filtering.
5. **Docker, Terraform & Cloud Networking:** Multi-stage Docker builds, Docker bridge networking vs `localhost`, Terraform state/variables/outputs, RDS security groups, HTTPS termination, and secret management without committing `.env`.

---

## 9. Final Level 5 Completion Checklist

- [ ] Externalize `VITE_API_BASE_URL`, `EUREKA_URL`, and `DB_*` env vars with safe `localhost` defaults
- [ ] Add Spring Boot Actuator health endpoints for container/cloud probes
- [ ] Clean up `.gitignore` (`target/`, `node_modules/`, `dist/`, `logs/`, `*.log`, IDE files)
- [ ] Add `Dockerfile`s for all 8 backend services + `frontend`
- [ ] Add `docker-compose.yml` + `.env.example` and verify full containerized run
- [ ] Add `GeminiClientServiceTest`, `GatewayHomeController` AI route listing, and JaCoCo coverage
- [ ] Add Vitest + React Testing Library frontend tests (`npm test`)
- [ ] Extend `test-e2e.ps1` with AI Recommendation & Comparison checks
- [ ] Create `terraform/` AWS IaC (`terraform fmt` + `terraform validate` passing; no `apply` without approval)
- [ ] Create `.github/workflows/ci.yml` CI pipeline
- [ ] Update `README.md` and add `CLOUD_DEPLOYMENT.md`, `REVIEW3_DEMO_GUIDE.md`, `VIVA_PREPARATION.md`
- [ ] Commit cleanly (no secrets, no `target/`, no `dist/`) and push to `origin/main`
