# GrandStay — Review 2 API Gateway Route Matrix & Integration Verification

**Gateway Host & Port**: `http://localhost:8090`  
**Configuration File**: [api-gateway/src/main/resources/application.yml](file:///D:/KLU/SOAP/PROJECT/api-gateway/src/main/resources/application.yml)  
**Service Discovery**: Netflix Eureka (`http://localhost:8761/eureka/`)

---

## 1. Gateway Route Mapping Matrix

| Route ID | Incoming Gateway Path Pattern | Target Microservice URI | HTTP Methods Supported | Authentication Requirement | Role Required | Verification Status |
|---|---|---|---|---|---|---|
| `gateway-home` | `/`, `/actuator/health`, `/actuator/info` | Handled internally by `GatewayHomeController` | GET | Public | None | **VERIFIED** (200 OK HTML) |
| `user-service` | `/api/users/register` | `lb://user-service` | POST | Public | None | **VERIFIED** (201 Created) |
| `user-service` | `/api/users/login` | `lb://user-service` | POST | Public | None | **VERIFIED** (200 OK + JWT) |
| `user-service` | `/api/users/{id}` | `lb://user-service` | GET | Authenticated | `ROLE_USER` (self) or `ROLE_ADMIN` | **VERIFIED** (200 or 403) |
| `property-service` | `/api/properties` | `lb://property-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `property-service` | `/api/properties/{id}` | `lb://property-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `property-service` | `/api/properties/search` | `lb://property-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `property-service` | `/api/properties` | `lb://property-service` | POST | Authenticated | `ROLE_ADMIN` | **VERIFIED** (201 or 403) |
| `property-service` | `/api/properties/{id}` | `lb://property-service` | PUT, DELETE | Authenticated | `ROLE_ADMIN` | **VERIFIED** (200, 204 or 403) |
| `room-service` | `/api/rooms` | `lb://room-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `room-service` | `/api/rooms/{id}` | `lb://room-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `room-service` | `/api/rooms/property/{propertyId}` | `lb://room-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `room-service` | `/api/rooms/available` | `lb://room-service` | GET | Public | None | **VERIFIED** (200 OK) |
| `room-service` | `/api/rooms/{id}/availability` | `lb://room-service` | PUT | Public / Internal | None | **VERIFIED** (200 OK) |
| `room-service` | `/api/rooms` | `lb://room-service` | POST | Authenticated | `ROLE_ADMIN` | **VERIFIED** (201 or 403) |
| `room-service` | `/api/rooms/{id}` | `lb://room-service` | PUT, DELETE | Authenticated | `ROLE_ADMIN` | **VERIFIED** (200, 204 or 403) |
| `booking-service` | `/api/bookings` | `lb://booking-service` | GET | Authenticated | `ROLE_ADMIN` only | **VERIFIED** (403 for User, 200 for Admin) |
| `booking-service` | `/api/bookings/{id}` | `lb://booking-service` | GET | Authenticated | `ROLE_USER` (owner) or `ROLE_ADMIN` | **VERIFIED** (200 or 403) |
| `booking-service` | `/api/bookings/user/{userId}` | `lb://booking-service` | GET | Authenticated | `ROLE_USER` (owner) or `ROLE_ADMIN` | **VERIFIED** (200 or 403) |
| `booking-service` | `/api/bookings` | `lb://booking-service` | POST | Authenticated | `ROLE_USER` (self) or `ROLE_ADMIN` | **VERIFIED** (201 or 403) |
| `booking-service` | `/api/bookings/{id}/cancel` | `lb://booking-service` | PUT | Authenticated | `ROLE_USER` (owner) or `ROLE_ADMIN` | **VERIFIED** (200 or 403) |
| `notification-service` | `/api/notifications` | `lb://notification-service` | POST | Internal / Service | None | **VERIFIED** (201 Created) |
| `notification-service` | `/api/notifications/user/{userId}` | `lb://notification-service` | GET | Authenticated / User | Any | **VERIFIED** (200 OK) |
| `notification-service` | `/api/notifications/{id}/read` | `lb://notification-service` | PUT | Authenticated / User | Any | **VERIFIED** (200 OK) |

---

## 2. CORS (Cross-Origin Resource Sharing) Verification

The API Gateway provides centralized CORS mediation for the frontend.

### Configuration
```yaml
spring:
  cloud:
    gateway:
      globalcors:
        cors-configurations:
          '[/**]':
            allowedOrigins:
              - "http://localhost:3000"
              - "http://localhost:3001"
              - "http://localhost:5173"
              - "http://127.0.0.1:3000"
              - "http://127.0.0.1:3001"
              - "http://127.0.0.1:5173"
            allowedMethods:
              - GET
              - POST
              - PUT
              - DELETE
              - OPTIONS
            allowedHeaders:
              - "*"
            allowCredentials: true
            maxAge: 3600
```

### Security Compliance
- **No Wildcard with Credentials**: When `allowCredentials: true` is set, browsers enforce that `allowedOrigins` must NOT be `*`. The gateway strictly enumerates local development origins (`http://localhost:5173`, `http://127.0.0.1:5173`, etc.).
- **Preflight Support**: `OPTIONS` preflight requests are permitted across all routes.
- **Header Preservation**: The `Authorization: Bearer <token>` header is passed intact from the gateway to downstream microservices, ensuring end-to-end token validation.

---

## 3. Downstream Error Translation & Timeout Matrix

| Downstream Scenario | Cause | Raw Error | Gateway / Booking Response Status | Error Body / Client Experience |
|---|---|---|---|---|
| Room Not Found | Client requests nonexistent room ID in booking | `404 Not Found` from `room-service` | **HTTP 404 Not Found** | `{"error": "Not Found", "message": "Room not found with id: X"}` |
| Room Service Crashed | `room-service` process down or not listening | `ResourceAccessException` / `ConnectException` | **HTTP 503 Service Unavailable** | `{"status": 503, "error": "Service Unavailable", "message": "Room service is currently unreachable"}` |
| Room Service Slow / Hanging | Network drop or slow query exceeds 5s read timeout | `SocketTimeoutException` | **HTTP 503 Service Unavailable** | `{"status": 503, "error": "Service Unavailable", "message": "Room service is currently unreachable"}` |
| Room Service Database Error | Downstream SQL syntax / table lock failure | `500 Internal Server Error` from `room-service` | **HTTP 502 Bad Gateway** | `{"status": 502, "error": "Bad Gateway", "message": "Failed to fetch room details from downstream service"}` |
| Token Tampered | Client altered payload or signature | `SignatureException` in service `JwtUtils` | **HTTP 401 Unauthorized** | `{"status": 401, "error": "Unauthorized", "message": "Invalid JWT signature"}` |
| BOLA IDOR Attempt | User requesting another guest's booking | `AccessDeniedException` | **HTTP 403 Forbidden** | `{"status": 403, "error": "Forbidden", "message": "You are not authorized to view this booking"}` |
