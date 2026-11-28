# PS004 – Multi-Property Hospitality Reservation & Management System

A secure, scalable, and modular enterprise hospitality reservation and management system built using Spring Boot microservices, Spring Cloud (Eureka & API Gateway), MySQL, and a modern React frontend.

---

## 1. Project Title
**PS004 – Multi-Property Hospitality Reservations & Management System**

---

## 2. Problem Statement
Traditional hospitality reservation platforms often suffer from monolithic architectures that are difficult to scale independently across properties, prone to single points of failure, and vulnerable to race conditions resulting in double bookings. Multi-property hotel and resort operations require modular service boundaries for user identity, property catalogs, room inventories, real-time booking guarantees, and asynchronous notification delivery.

---

## 3. Objectives
- Architect and develop decoupled, production-grade Spring Boot microservices.
- Ensure centralized service registration and discovery via Netflix Eureka.
- Implement unified edge routing and global CORS management via Spring Cloud Gateway.
- Enforce role-based access control (RBAC) and stateless authentication via JSON Web Tokens (JWT).
- Implement robust double-booking prevention guaranteeing zero overlapping reservations for confirmed rooms.
- Deliver an interactive, responsive React frontend communicating through the API Gateway.
- Provide comprehensive automated Postman test suites and end-to-end verification scripts.

---

## 4. Features
- **Guest Capabilities**:
  - Secure registration and login with BCrypt password hashing.
  - Multi-property discovery and detailed property exploration.
  - Room inventory filtering by room type (Single, Double, Suite, Presidential), price, capacity, and availability.
  - Interactive reservation system with automated price and duration calculations.
  - Real-time double-booking rejection (HTTP 409 Conflict).
  - Personal reservation management ("My Bookings") with instant cancellation.
  - Notification inbox tracking booking confirmations and cancellations.
- **Administrator / Property Manager Capabilities**:
  - Property catalog management (Create, Update, Delete properties).
  - Room inventory management (Add rooms to properties, update details, toggle availability status).
  - Full system booking oversight (inspect all customer bookings).

---

## 5. Technology Stack
- **Backend**:
  - Java 21 (LTS)
  - Spring Boot 3.2.5
  - Spring Cloud 2023.0.1 (Eureka Server, Eureka Client, Spring Cloud Gateway)
  - Spring Data JPA (Hibernate)
  - Spring Security & BCrypt Password Encoder
  - JSON Web Tokens (JJWT 0.11.5)
  - Maven 3.9.6 (Multi-module architecture)
- **Database**:
  - MySQL 8.0 (5 isolated microservice schemas)
- **Frontend**:
  - React 18, Vite 5
  - Lucide Icons, Modern CSS Design System
  - Axios with automated JWT interceptors
- **Testing & Tooling**:
  - Postman / Newman
  - PowerShell automated verification suites

---

## 6. Microservices & Ports

| Microservice | Port | Database Schema | Description |
|---|---|---|---|
| `eureka-server` | **8761** | N/A | Service discovery and registry |
| `api-gateway` | **8090** | N/A | Central routing, CORS & discovery locator |
| `user-service` | **8081** | `hospitality_user_db` | User registration, login, JWT & security |
| `property-service` | **8082** | `hospitality_property_db` | Multi-property catalog and search |
| `room-service` | **8083** | `hospitality_room_db` | Room inventory and availability |
| `booking-service` | **8084** | `hospitality_booking_db` | Bookings, concurrency control & cancellation |
| `notification-service` | **8085** | `hospitality_notification_db` | Event notifications for bookings & cancellations |
| `React Frontend` | **5173** | N/A | Single-page client application |

---

## 7. Architecture Diagram

```
                              [ React Frontend (Port 5173) ]
                                            │
                                            ▼
                              [ API Gateway (Port 8090) ]
                                            │
        ┌──────────────┬────────────────────┼──────────────────┬─────────────────┐
        ▼              ▼                    ▼                  ▼                 ▼
[ User Service ] [ Property Svc ]     [ Room Svc ]     [ Booking Svc ]   [ Notification Svc ]
     :8081          :8082                :8083              :8084             :8085
        │              │                    │                  │                 │
        ▼              ▼                    ▼                  ▼                 ▼
[ MySQL: user ] [ MySQL: property ]  [ MySQL: room ]    [ MySQL: booking ] [ MySQL: notif ]
        ▲              ▲                    ▲                  ▲                 ▲
        └──────────────┴────────────────────┼──────────────────┴─────────────────┘
                                            │
                               [ Eureka Server (Port 8761) ]
```

---

## 8. Database Design

### 8.1 User Service (`hospitality_user_db`)
- **Table: `users`**
  - `user_id` BIGINT AUTO_INCREMENT PRIMARY KEY
  - `name` VARCHAR(100) NOT NULL
  - `email` VARCHAR(100) NOT NULL UNIQUE
  - `password` VARCHAR(255) NOT NULL (BCrypt hash)
  - `role` VARCHAR(20) NOT NULL ('USER', 'ADMIN')
  - `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP

### 8.2 Property Service (`hospitality_property_db`)
- **Table: `properties`**
  - `property_id` BIGINT AUTO_INCREMENT PRIMARY KEY
  - `name` VARCHAR(150) NOT NULL
  - `location` VARCHAR(150) NOT NULL
  - `description` TEXT
  - `contact` VARCHAR(100) NOT NULL

### 8.3 Room Service (`hospitality_room_db`)
- **Table: `rooms`**
  - `room_id` BIGINT AUTO_INCREMENT PRIMARY KEY
  - `property_id` BIGINT NOT NULL
  - `room_number` VARCHAR(50) NOT NULL
  - `room_type` VARCHAR(50) NOT NULL
  - `price` DOUBLE NOT NULL
  - `capacity` INT NOT NULL
  - `availability_status` VARCHAR(30) NOT NULL ('AVAILABLE', 'BOOKED', 'MAINTENANCE')
  - *Indexes*: `idx_property`, `idx_availability`

### 8.4 Booking Service (`hospitality_booking_db`)
- **Table: `bookings`**
  - `booking_id` BIGINT AUTO_INCREMENT PRIMARY KEY
  - `user_id` BIGINT NOT NULL
  - `room_id` BIGINT NOT NULL
  - `check_in_date` DATE NOT NULL
  - `check_out_date` DATE NOT NULL
  - `booking_date` TIMESTAMP DEFAULT CURRENT_TIMESTAMP
  - `status` VARCHAR(30) NOT NULL ('CONFIRMED', 'CANCELLED', 'PENDING')
  - *Indexes*: `idx_room_dates (room_id, check_in_date, check_out_date, status)`, `idx_user`

### 8.5 Notification Service (`hospitality_notification_db`)
- **Table: `notifications`**
  - `notification_id` BIGINT AUTO_INCREMENT PRIMARY KEY
  - `user_id` BIGINT NOT NULL
  - `booking_id` BIGINT NOT NULL
  - `message` TEXT NOT NULL
  - `type` VARCHAR(50) NOT NULL ('BOOKING_CONFIRMED', 'BOOKING_CANCELLED')
  - `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP
  - `status` VARCHAR(30) NOT NULL ('UNREAD', 'READ')

---

## 9. API Endpoints

All endpoints are routed through the API Gateway on `http://localhost:8090`:

### User Service (`/api/users/**`)
- `POST /api/users/register` - Register new user (USER or ADMIN)
- `POST /api/users/login` - Authenticate and return JWT token
- `GET /api/users/{id}` - Retrieve user details by ID

### Property Service (`/api/properties/**`)
- `GET /api/properties` - List properties (optional `?search=keyword`)
- `GET /api/properties/{id}` - Retrieve single property details
- `POST /api/properties` - Create property *(Admin only)*
- `PUT /api/properties/{id}` - Update property *(Admin only)*
- `DELETE /api/properties/{id}` - Delete property *(Admin only)*

### Room Service (`/api/rooms/**`)
- `GET /api/rooms` - List all rooms
- `GET /api/rooms/{id}` - Retrieve room details
- `GET /api/rooms/property/{propertyId}` - List rooms belonging to a property
- `GET /api/rooms/available` - List currently available rooms
- `POST /api/rooms` - Create room *(Admin only)*
- `PUT /api/rooms/{id}` - Update room *(Admin only)*
- `PUT /api/rooms/{id}/availability?status=AVAILABLE` - Update room status
- `DELETE /api/rooms/{id}` - Delete room *(Admin only)*

### Booking Service (`/api/bookings/**`)
- `POST /api/bookings` - Create reservation *(Protected with double-booking prevention)*
- `GET /api/bookings/{id}` - Retrieve booking details
- `GET /api/bookings/user/{userId}` - Retrieve bookings for specific user
- `GET /api/bookings` - List all system bookings *(Admin only)*
- `PUT /api/bookings/{id}/cancel` - Cancel existing booking

### Notification Service (`/api/notifications/**`)
- `POST /api/notifications` - Create notification
- `GET /api/notifications/user/{userId}` - Retrieve user notifications
- `PUT /api/notifications/{id}/read` - Mark notification as read

---

## 10. Authentication & JWT Security
- **Algorithm**: HMAC SHA-256 (`HS256`)
- **Claims**: `userId`, `email`, `role`, `name`, `sub`
- **Password Storage**: BCrypt hashing (strength 10)
- **Token Format**: `Authorization: Bearer <token>`
- **Security Rules**:
  - Public: Registration, Login, Viewing properties, Viewing rooms
  - Authenticated: Creating bookings, canceling own bookings, viewing own bookings & notifications
  - Admin: Creating, updating, and deleting properties and rooms; viewing all bookings

---

## 11. Booking Flow
1. Guest logs in and receives JWT token.
2. Guest selects a property and views associated rooms.
3. Guest chooses room and enters check-in & check-out dates.
4. Booking Service validates room existence via Room Service.
5. Booking Service verifies dates (`check_out > check_in` and `check_in >= today`).
6. Double-booking check executes. If no collision, booking is saved with status `CONFIRMED`.
7. Room availability status is updated.
8. Booking Service calls Notification Service to generate `BOOKING_CONFIRMED` event.
9. Frontend renders confirmation and redirects to "My Bookings".

---

## 12. Double-Booking Prevention Mechanism
Double booking is prevented through a multi-layered concurrency guarantee:
1. **Mathematical Overlap Condition**:
   Two date intervals `[NewIn, NewOut)` and `[ExistingIn, ExistingOut)` overlap if and only if:
   ```sql
   SELECT COUNT(b) FROM Booking b 
   WHERE b.roomId = :roomId 
     AND b.status = 'CONFIRMED' 
     AND b.checkInDate < :checkOutDate 
     AND b.checkOutDate > :checkInDate
   ```
2. **Synchronized Concurrency Lock**:
   Fine-grained per-room memory locks (`ConcurrentHashMap<Long, Object>`) prevent simultaneous incoming requests for the same room from racing between check and insert.
3. **HTTP 409 Conflict Response**:
   When an overlap is detected, the service immediately throws `RoomAlreadyBookedException`, which `GlobalExceptionHandler` converts into:
   ```json
   {
     "timestamp": "2026-09-17T12:17:34",
     "status": 409,
     "error": "Conflict",
     "message": "Room is already booked for the selected dates."
   }
   ```

---

## 13. How to Run the Project

### Prerequisites
- Java 21 JDK installed
- Maven 3.9+ installed
- Node.js 18+ & npm installed
- MySQL 8.0 running on `localhost:3306` with user `root` and password `1234`

### Step 1: Initialize MySQL Databases
Run the SQL initialization script:
```bash
mysql -u root -p1234 < database-init.sql
```

### Step 2: Build All Microservices
From the project root:
```bash
mvn clean package -DskipTests
```

### Step 3: Run All Services
You can run the provided startup script:
- **Windows Batch**: Double click or run `start-all-services.bat`
- **PowerShell**: Run `powershell -ExecutionPolicy Bypass -File start-all-services.ps1`

Or launch each service in its own terminal:
```bash
# 1. Eureka Server (8761)
java -jar eureka-server/target/eureka-server-1.0.0.jar

# 2. User Service (8081)
java -jar user-service/target/user-service-1.0.0.jar

# 3. Property Service (8082)
java -jar property-service/target/property-service-1.0.0.jar

# 4. Room Service (8083)
java -jar room-service/target/room-service-1.0.0.jar

# 5. Booking Service (8084)
java -jar booking-service/target/booking-service-1.0.0.jar

# 6. Notification Service (8085)
java -jar notification-service/target/notification-service-1.0.0.jar

# 7. API Gateway (8090)
java -jar api-gateway/target/api-gateway-1.0.0.jar

# 8. React Frontend (5173)
cd frontend
npm run dev
```

### Step 4: Access Applications
- **React Frontend**: `http://localhost:5173`
- **API Gateway**: `http://localhost:8090`
- **Eureka Dashboard**: `http://localhost:8761`

---

## 14. How to Test Using Postman

### Step 1: Import Files into Postman
1. Open Postman.
2. Click **Import**.
3. Select `postman/Hospitality_Reservation_System.postman_collection.json`.
4. Select `postman/Hospitality_Reservation_Environment.postman_environment.json`.
5. Select the imported environment **"Hospitality Reservation Environment"**.

### Step 2: Execute Collection Runner
Run the collection in sequence:
1. **1. Authentication**: Registers Admin, User A, User B and saves their JWT tokens.
2. **2. Property Service**: Admin creates property "Azure Bay Resort".
3. **3. Room Service**: Admin adds Room 101 to the property.
4. **4. Double Booking Prevention Test**:
   - **4.1 User A Books Room 101** (2026-09-20 to 2026-09-22) -> Returns `201 Created` with status `CONFIRMED`.
   - **4.2 User B Attempts Overlapping Booking** (2026-09-21 to 2026-09-23) -> Returns `409 Conflict` with `"Room is already booked for the selected dates."`.
5. **5. Booking Management & Cancellation**:
   - Get Booking details.
   - User A cancels booking -> Returns status `CANCELLED`.
6. **6. Notification Service**:
   - Verify booking confirmation and cancellation notifications.

### Step 3: Run Automated PowerShell Test
You can also run the complete automated test from terminal:
```powershell
powershell -ExecutionPolicy Bypass -File test-e2e.ps1
```
