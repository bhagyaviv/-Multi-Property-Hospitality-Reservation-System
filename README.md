# GrandStay — Multi-Property Hospitality Reservation & AI Recommendation System

A production-ready, containerized Spring Boot microservices platform built with **Java 21**, **Spring Boot 3.2.5**, **Spring Cloud (Eureka & API Gateway)**, **JWT / Spring Security**, **MySQL 8.0**, **React 18 + Vite 5**, **Docker Compose**, and **Terraform (AWS)**.

---

## 1. Microservices Architecture

| Service | Port | Schema | Responsibility |
|---|---|---|---|
| `eureka-server` | `8761` | — | Service discovery & registry |
| `api-gateway` | `8090` | — | Central routing, CORS, load balancing (`lb://`) |
| `user-service` | `8081` | `hospitality_user_db` | Registration, BCrypt hashing, JWT issuance, RBAC |
| `property-service` | `8082` | `hospitality_property_db` | Property catalog & search |
| `room-service` | `8083` | `hospitality_room_db` | Room inventory, pricing, capacity, status |
| `booking-service` | `8084` | `hospitality_booking_db` | Reservations, double-booking prevention, payment countdown, auto-expiry, date availability |
| `notification-service` | `8085` | `hospitality_notification_db` | JWT-secured inbox + Gmail SMTP booking confirmation emails |
| `ai-recommendation-service` | `8086` | — | Grounded AI Travel & Hotel Recommendation Assistant (Gemini + Deterministic fallback) |
| `frontend` (React/Vite) | `5173` / `3000` | — | Customer & Admin SPA + AI Assistant UI |

---

## 2. Key Implemented Features
- **Zero-Trust JWT & RBAC:** Stateless HS256 JWT validation on all protected microservices; `CUSTOMER` vs `ADMIN` enforcement; strict ownership checks.
- **Secure Forgot & Reset Password:** `POST /api/auth/forgot-password` & `POST /api/auth/reset-password` with SHA-256 hashed single-use 15-minute tokens, rate limiting, Gmail SMTP reset links, and React `/forgot-password` & `/reset-password` flows.
- **Double-Booking Prevention & Payment Countdown:** `PENDING_PAYMENT` holds with configurable deadline (`BOOKING_PAYMENT_DEADLINE_SECONDS`), live countdown UI, backend `@Scheduled` expiry & room release, and simulated payment flow.
- **Gmail SMTP Email Confirmation:** Resolves authenticated customer's registered email from trusted `user-service` data, prevents duplicates, preserves confirmed bookings on SMTP failure, and tracks `SENT` / `FAILED` / `SKIPPED`.
- **AI Travel & Hotel Recommendation Assistant:** Natural-language search, budget/location/amenity/date matching grounded 100% in live `property-service`, `room-service`, and `booking-service` data, 2–3 property comparison, and `Select & Book` handoff.
- **Cloud & Container Readiness:** Multi-stage `Dockerfile`s for every service, `docker-compose.yml`, AWS Terraform IaC (`terraform/`), and GitHub Actions CI (`.github/workflows/ci.yml`).

---

## 3. Quick Start

### Option A: Docker Compose (Recommended)
```bash
cp .env.example .env
# Edit .env with strong JWT_SECRET, DB_PASSWORD, and optional MAIL_* / GEMINI_API_KEY
docker compose up --build -d
```
- Frontend: `http://localhost:3000`
- API Gateway: `http://localhost:8090`
- Eureka Dashboard: `http://localhost:8761`

### Option B: Local Windows PowerShell
```powershell
mvn package
.\run-all.ps1
```
- Frontend: `http://localhost:5173`
- API Gateway: `http://localhost:8090`

---

## 4. Testing
```bash
# Backend unit & integration tests + JaCoCo coverage across all 9 Maven modules
mvn test

# Frontend Vitest unit tests & production build
cd frontend
npm test
npm run build
```

---

## 5. Additional Documentation
- [AI_RECOMMENDATION_ARCHITECTURE.md](AI_RECOMMENDATION_ARCHITECTURE.md)
- [AI_RECOMMENDATION_API.md](AI_RECOMMENDATION_API.md)
- [AI_RECOMMENDATION_DEMO.md](AI_RECOMMENDATION_DEMO.md)
- [CLOUD_DEPLOYMENT.md](CLOUD_DEPLOYMENT.md)
- [REVIEW3_DEMO_GUIDE.md](REVIEW3_DEMO_GUIDE.md)
- [VIVA_PREPARATION.md](VIVA_PREPARATION.md)
- [PASSWORD_RESET_DOCUMENTATION.md](PASSWORD_RESET_DOCUMENTATION.md)
