# GrandStay Review 3 Demonstration Guide

## 1. Pre-Demo Verification
```powershell
mvn test
cd frontend; npm test; npm run build; cd ..
.\verify-eureka-links.ps1
.\test-e2e.ps1
```

## 2. Live Demo Script (5 Minutes)
1. **Service Discovery & Gateway (`http://localhost:8761`, `http://localhost:8090`):**
   - Show all 7 registered microservices (`API-GATEWAY`, `USER-SERVICE`, `PROPERTY-SERVICE`, `ROOM-SERVICE`, `BOOKING-SERVICE`, `NOTIFICATION-SERVICE`, `AI-RECOMMENDATION-SERVICE`).
2. **AI Travel & Hotel Recommendation Assistant (`http://localhost:5173` -> AI Assistant):**
   - Sign in as a customer.
   - Enter a natural-language query with budget, guests, and dates.
   - Highlight grounded pricing, match score, live date availability badge, and 2–3 property comparison table.
   - Click **Select & Book** to show safe handoff into `BookingModal` with prefilled dates (never auto-booked).
3. **Booking Payment Countdown & Gmail Confirmation:**
   - Submit booking -> show `PENDING_PAYMENT` countdown timer -> complete simulated payment -> show `CONFIRMED`, `PAID`, and email delivery status (`SENT` / `FAILED` / `SKIPPED`).
4. **Testing, Docker & Terraform Evidence:**
   - Show `mvn test` (9 modules), `npm test` (Vitest), `docker-compose.yml`, `terraform/`, and `.github/workflows/ci.yml`.
