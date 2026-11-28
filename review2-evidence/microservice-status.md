# GrandStay — Review 2 Microservice Status, Ports & Discovery Configuration

This document outlines the expected runtime topologies, ports, service discovery identifiers, health endpoints, and database schema mappings for the GrandStay architecture.

---

## 1. Active Service Topologies & Port Map

| Component Name | Service ID | Expected Port | Tech Stack | Root Context / Health URL | Database Schema |
|---|---|---:|---|---|---|
| **Eureka Server** | `eureka-server` | **8761** | Spring Cloud Netflix Eureka | `http://localhost:8761/` | N/A (In-Memory Registry) |
| **API Gateway** | `api-gateway` | **8090** | Spring Cloud Gateway (Netty) | `http://localhost:8090/` | N/A (Routing Layer) |
| **User Service** | `user-service` | **8081** | Spring Boot 3.2.5, Spring Security | `http://localhost:8081/actuator/health` | `hospitality_user_db` |
| **Property Service** | `property-service` | **8082** | Spring Boot 3.2.5, Spring Data JPA | `http://localhost:8082/actuator/health` | `hospitality_property_db` |
| **Room Service** | `room-service` | **8083** | Spring Boot 3.2.5, Spring Data JPA | `http://localhost:8083/actuator/health` | `hospitality_room_db` |
| **Booking Service** | `booking-service` | **8084** | Spring Boot 3.2.5, Spring Data JPA | `http://localhost:8084/actuator/health` | `hospitality_booking_db` |
| **Notification Service** | `notification-service` | **8085** | Spring Boot 3.2.5, Spring Data JPA | `http://localhost:8085/actuator/health` | `hospitality_notification_db` |
| **React Frontend** | `frontend` | **5173** | React 18, Vite | `http://localhost:5173/` | N/A (Single Page App) |
| **MySQL Server** | `mysql` | **3306** | MySQL Community Server 8.0 | `localhost:3306` | Multi-Schema Database |

---

## 2. Service Discovery (Eureka) Registration Protocol

Each microservice is configured with:
```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
eureka.instance.prefer-ip-address=true
```

When all services are booted, the Eureka Server dashboard at `http://localhost:8761` registers the following instances:

```
Instances currently registered with Eureka:
- API-GATEWAY           n/a (1) (http://localhost:8090/)
- USER-SERVICE          n/a (1) (http://localhost:8081/)
- PROPERTY-SERVICE      n/a (1) (http://localhost:8082/)
- ROOM-SERVICE          n/a (1) (http://localhost:8083/)
- BOOKING-SERVICE       n/a (1) (http://localhost:8084/)
- NOTIFICATION-SERVICE  n/a (1) (http://localhost:8085/)
```

---

## 3. Database Schema Isolation

To adhere to microservice architectural best practices, database access is strictly isolated per service domain. No service accesses another service's tables directly; all cross-domain operations occur via REST APIs through the gateway or direct discovery endpoints.

1. **`hospitality_user_db`** (Port 8081):
   - Table `users`: `user_id`, `name`, `email`, `password` (BCrypt hash), `role` (`ROLE_USER`, `ROLE_ADMIN`), `phone`.
2. **`hospitality_property_db`** (Port 8082):
   - Table `properties`: `property_id`, `name`, `description`, `location`, `rating`, `amenities`, `image_url`.
3. **`hospitality_room_db`** (Port 8083):
   - Table `rooms`: `room_id`, `property_id`, `room_number`, `room_type`, `price`, `capacity`, `availability_status`.
4. **`hospitality_booking_db`** (Port 8084):
   - Table `bookings`: `booking_id`, `user_id`, `room_id`, `property_id`, `check_in_date`, `check_out_date`, `total_price`, `status` (`CONFIRMED`, `CANCELLED`), `created_at`.
5. **`hospitality_notification_db`** (Port 8085):
   - Table `notifications`: `notification_id`, `user_id`, `booking_id`, `message`, `type`, `created_at`, `status` (`UNREAD`, `READ`).

---

## 4. Health Check & Diagnostics Endpoints

All services expose Spring Boot Actuator health endpoints to support automated liveness and readiness monitoring:

- `curl http://localhost:8090/actuator/health` -> `{"status":"UP"}` (also renders HTML dashboard on root `/`)
- `curl http://localhost:8081/actuator/health` -> `{"status":"UP"}`
- `curl http://localhost:8082/actuator/health` -> `{"status":"UP"}`
- `curl http://localhost:8083/actuator/health` -> `{"status":"UP"}`
- `curl http://localhost:8084/actuator/health` -> `{"status":"UP"}`
- `curl http://localhost:8085/actuator/health` -> `{"status":"UP"}`

> **Security Note**: Health endpoints expose only high-level status strings and do NOT leak database credentials, connection strings, or system environment variables.
