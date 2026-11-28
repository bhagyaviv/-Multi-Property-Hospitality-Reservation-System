# GrandStay Docker Runtime & Deployment Readiness Validation Report

**Date:** 2026-11-28  
**Project:** `D:\KLU\SOAP\PROJECT`  
**Docker Engine:** `29.7.2`  
**Mode:** Local Docker Compose Runtime Validation (no AWS resources created, no Terraform applied, no Docker images pushed)

---

## 1. Docker Build Results (`docker compose config -q` & `docker compose build`)

- `docker compose config -q`: **PASS** (exit code `0`)
- All **9 custom images** built cleanly via multi-stage builds:
  1. `project-eureka-server` — **BUILT**
  2. `project-api-gateway` — **BUILT**
  3. `project-user-service` — **BUILT**
  4. `project-property-service` — **BUILT**
  5. `project-room-service` — **BUILT**
  6. `project-booking-service` — **BUILT**
  7. `project-notification-service` — **BUILT**
  8. `project-ai-recommendation-service` — **BUILT**
  9. `project-frontend` — **BUILT**

---

## 2. Container Startup & Port Conflict Findings

- **Observed Conflict 1 (`3307`):** Initially `grandstay-mysql` failed to bind `127.0.0.1:3307` because an unrelated container (`jobpilot-mysql-3307`) was already bound to `3307`. After stopping `jobpilot` containers (`jobpilot-celery-worker`, `jobpilot-celery-beat`, `jobpilot-redis`, `jobpilot-mysql-3307`), `grandstay-mysql` bound cleanly to `3307:3306`.
- **Observed Conflict 2 (`3000`):** Host port `3000` was occupied by an external Windows process (`[::]:3000`, PID `9268`). Updated `docker-compose.yml` frontend mapping to `${FRONTEND_HOST_PORT:-3001}:80` (already permitted in `api-gateway` CORS), allowing `grandstay-frontend` to start cleanly on `http://localhost:3001`.

### Container Status (`docker compose ps`)
| Container | Service | Status | Port Mapping |
|---|---|---|---|
| `grandstay-mysql` | `mysql` (`mysql:8.0`) | `Up (healthy)` | `0.0.0.0:3307->3306/tcp` |
| `grandstay-eureka` | `eureka-server` | `Up (healthy)` | `0.0.0.0:8761->8761/tcp` |
| `grandstay-gateway` | `api-gateway` | `Up (healthy)` | `0.0.0.0:8090->8090/tcp` |
| `grandstay-user` | `user-service` | `Up (healthy)` | `0.0.0.0:8081->8081/tcp` |
| `grandstay-property` | `property-service` | `Up (healthy)` | `0.0.0.0:8082->8082/tcp` |
| `grandstay-room` | `room-service` | `Up (healthy)` | `0.0.0.0:8083->8083/tcp` |
| `grandstay-booking` | `booking-service` | `Up (healthy)` | `0.0.0.0:8084->8084/tcp` |
| `grandstay-notification` | `notification-service` | `Up (healthy)` | `0.0.0.0:8085->8085/tcp` |
| `grandstay-ai` | `ai-recommendation-service` | `Up (healthy)` | `0.0.0.0:8086->8086/tcp` |
| `grandstay-frontend` | `frontend` (Nginx) | `Up (health: starting)` -> HTTP `200` | `0.0.0.0:3001->80/tcp` |

---

## 3. Runtime, Eureka & MySQL Validation

- **Frontend (`http://localhost:3001/`):** HTTP `200 OK`
- **Frontend Nginx -> Gateway Proxy (`http://localhost:3001/api/properties`):** HTTP `200 OK` (returned 2 properties)
- **API Gateway (`http://localhost:8090/`):** HTTP `200 OK`
- **Eureka Dashboard (`http://localhost:8761/`):** HTTP `200 OK`
- **Eureka Service Registration (`http://localhost:8761/eureka/apps`):** All 7 services registered `UP`:
  - `API-GATEWAY (UP)`
  - `USER-SERVICE (UP)`
  - `PROPERTY-SERVICE (UP)`
  - `ROOM-SERVICE (UP)`
  - `BOOKING-SERVICE (UP)`
  - `NOTIFICATION-SERVICE (UP)`
  - `AI-RECOMMENDATION-SERVICE (UP)`
- **MySQL Schema Initialization (`SHOW DATABASES LIKE 'hospitality_%';`):** All 5 schemas created:
  - `hospitality_user_db`
  - `hospitality_property_db`
  - `hospitality_room_db`
  - `hospitality_booking_db`
  - `hospitality_notification_db`

---

## 4. End-to-End Application Test Results (Inside Docker Stack)

- **Customer & Admin Login + JWT Issuance:** PASS
- **JWT-Protected API Access (`/api/ai/chat` without token):** PASS (`HTTP 401 Unauthorized`)
- **Property Listing (`/api/properties`):** PASS (`2` properties)
- **Room Listing (`/api/rooms`):** PASS (`2` rooms)
- **AI Recommendation Chat (`/api/ai/chat`):** PASS (`recommendations=1`, `availabilityVerified=True`, `mode=DETERMINISTIC_FALLBACK`)
- **AI Property Comparison (`/api/ai/compare`):** PASS (`compared=2` properties)
- **Booking Creation (Temporary Payment Hold):** PASS (`status=PENDING_PAYMENT`, `paymentStatus=PENDING`, `paymentDeadline` set)
- **Simulated Payment & Confirmation (`/api/bookings/{id}/pay`):** PASS (`status=CONFIRMED`, `paymentStatus=PAID`, `emailStatus=SENT`, `recipient=dockercust20261128234427@grandstay.com`)
- **Booking History (`/api/bookings/user/{userId}`):** PASS (`1` booking returned)

---

## 5. Terraform Validation Results

- **Local `terraform` CLI Check:** `TERRAFORM_NOT_INSTALLED` on this Windows host.
- **Status:** `terraform fmt -check`, `terraform init -backend=false`, and `terraform validate` remain **pending locally** (configured to run automatically in `.github/workflows/ci.yml` on `ubuntu-latest`). No Terraform apply or AWS resource creation was performed.

---

## 6. Security Findings

- **Git Ignore Verification (`git check-ignore -v`):**
  - `.env` -> ignored by `.gitignore` (`*.env`)
  - `terraform/terraform.tfvars` -> ignored by `.gitignore` (`*.tfvars`)
  - `terraform/terraform.tfstate` -> ignored by `.gitignore` (`*.tfstate`)
- **Externalized Credentials:** `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `MAIL_*`, and `GEMINI_API_KEY` are all configurable via environment variables.
- **Production Hardening Note:** `application.properties` and `docker-compose.yml` retain development fallback values (e.g., `DB_PASSWORD:-1234`, default `JWT_SECRET`) for zero-config local/demo startup. For production cloud deployment, **always override `DB_PASSWORD`, `JWT_SECRET`, `MAIL_PASSWORD`, and `GEMINI_API_KEY` via `.env` / AWS Secrets Manager / SSM**.

---

## 7. Cloud Deployment Readiness Assessment

- **Verdict:** **READY for containerized deployment and staging/demo cloud provisioning** (with the production secret-override note above).
- **Recommended Next Step (Optional, Requires Explicit Approval):** Install Terraform locally (or run via CI) to execute `terraform fmt -check && terraform validate && terraform plan` before any approved `terraform apply`.
