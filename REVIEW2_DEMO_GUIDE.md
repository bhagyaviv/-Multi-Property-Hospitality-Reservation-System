# GRANDSTAY — REVIEW 2 LIVE DEMONSTRATION GUIDE

**Project Path:** `D:\KLU\SOAP\PROJECT`  
**Service Ports:**
- Eureka Server: `8761`
- API Gateway: `8090`
- User Service: `8081`
- Property Service: `8082`
- Room Service: `8083`
- Booking Service: `8084`
- Notification Service: `8085`
- React Frontend: `5173`
- MySQL 8.0: `3306`

---

## Step 1: Start All Services
1. Ensure MySQL80 is running on port `3306` and local `.env` (excluded from Git) contains `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, and `NOTIFICATION_EMAIL_ENABLED=true`.
2. Launch all microservices and frontend:
   ```powershell
   cd D:\KLU\SOAP\PROJECT
   .\run-all.ps1
   ```
3. Verify all 8 endpoints respond `HTTP 200 OK`:
   ```powershell
   .\verify-eureka-links.ps1
   ```

---

## Step 2: Verify Eureka Service Registry
Open **[http://localhost:8761](http://localhost:8761)** in the browser and verify all 6 applications are `UP`:
- `API-GATEWAY` (`8090`)
- `USER-SERVICE` (`8081`)
- `PROPERTY-SERVICE` (`8082`)
- `ROOM-SERVICE` (`8083`)
- `BOOKING-SERVICE` (`8084`)
- `NOTIFICATION-SERVICE` (`8085`)

---

## Step 3: Verify API Gateway Routing
Show API Gateway status page at **[http://localhost:8090](http://localhost:8090)** and explain route mappings in `api-gateway/src/main/resources/application.yml`:
- `/api/users/**` $\rightarrow$ `lb://user-service`
- `/api/properties/**` $\rightarrow$ `lb://property-service`
- `/api/rooms/**` $\rightarrow$ `lb://room-service`
- `/api/bookings/**` $\rightarrow$ `lb://booking-service`
- `/api/notifications/**` $\rightarrow$ `lb://notification-service`

---

## Step 4: Register / Login & Obtain JWT
**Frontend:** Open **[http://localhost:5173](http://localhost:5173)** $\rightarrow$ Sign In (or Register a new account with a real Gmail address).  
**API Sample (`POST http://localhost:8090/api/users/login`):**
```json
{
  "email": "usera@hospitality.com",
  "password": "<user-password>"
}
```
**Expected Response (`200 OK`):** Returns `{ "token": "<jwt>", "userId": 2, "email": "...", "role": "USER" }`.

---

## Step 5 & 6: Protected Endpoints & Role-Based Authorization
- **Without JWT:** `GET http://localhost:8090/api/bookings/user/2` $\rightarrow$ `401 Unauthorized` (`{"error":"Unauthorized",...}`)
- **Cross-User Access:** User B token calling `GET http://localhost:8090/api/notifications/user/2` $\rightarrow$ `403 Forbidden`
- **Role-Based Access:** Regular `USER` calling `GET http://localhost:8090/api/bookings` or `POST http://localhost:8090/api/properties` $\rightarrow$ `403 Forbidden`; `ADMIN` succeeds (`200`/`201`).

---

## Step 7: Show Property & Room Data
- In React UI: Navigate to **Properties** $\rightarrow$ select a property $\rightarrow$ **View Rooms**.
- API: `GET http://localhost:8090/api/properties` and `GET http://localhost:8090/api/rooms`.

---

## Step 8 & 9: Create Booking, Payment Countdown & Payment Success
1. Select a room in React UI $\rightarrow$ choose future Check-In & Check-Out dates $\rightarrow$ click **Reserve & Proceed to Payment**.
2. **Observe Countdown Screen:**
   - Displays **Booking ID**, **`PENDING_PAYMENT`** status badge, **Payment Deadline**, live **`MM:SS` countdown timer**, and **Simulated Payment Workflow (Demo)** notice.
3. Click **Proceed to Payment** (`POST http://localhost:8090/api/bookings/{id}/pay` with `{"simulateFailure":false,"paymentMethod":"SIMULATED_CARD"}`).
4. **Observe Confirmation Screen:**
   - Status updates to **`CONFIRMED`**, payment status to **`PAID (Simulated)`**.
   - **Email Confirmation Card** displays recipient email, Booking ID, and delivery status (`SENT` when Gmail SMTP is configured).

---

## Step 10 & 11: Payment Failure, Expiry & Room Release
1. **Simulated Payment Failure:** Click **Simulate Payment Failure** (`{"simulateFailure":true}`) $\rightarrow$ backend returns `402 Payment Required`, booking stays `PENDING_PAYMENT` so the user can retry before the deadline.
2. **Backend Expiry & Room Release:** When the countdown reaches `00:00` (configurable via `BOOKING_PAYMENT_DEADLINE_SECONDS`, default `120s`), the backend scheduler (`@Scheduled(fixedDelay = 10000)`) and read/pay guards mark the booking **`EXPIRED`**, release room availability (`AVAILABLE`), and reject late payment with `410 Gone`.
3. **Concurrent / Overlapping Booking Prevention:** While a booking is `PENDING_PAYMENT` or `CONFIRMED`, another user attempting overlapping dates receives `409 Conflict`.

---

## Step 12 & 13: Confirmation Email, My Bookings & Notifications
1. Check **My Bookings**: Shows `PENDING_PAYMENT` (with live countdown + **Proceed to Payment**), `CONFIRMED` (with amount, `PAID`, and email recipient/status), `EXPIRED` (with **Book Again**), and `CANCELLED`.
2. Check **Notifications**: Displays in-app `BOOKING_PENDING_PAYMENT`, `BOOKING_CONFIRMED`, `BOOKING_EXPIRED`, and `BOOKING_CANCELLED` alerts with **Mark as Read**.
3. Check the authenticated user's Gmail inbox for **`GrandStay Booking Confirmation - Reservation #<id>`**.

---

## Step 14 & 15: Run Tests & Verify GitHub State
```powershell
# Full Maven test suite across all 8 modules
mvn test

# Live API Gateway end-to-end acceptance test
.\test-e2e.ps1

# React production build
cd frontend && npm run build

# Verify clean Git status & latest commits
git status --short
git log -n 5 --oneline
```
