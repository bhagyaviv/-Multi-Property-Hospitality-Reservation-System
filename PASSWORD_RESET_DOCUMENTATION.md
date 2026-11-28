# GrandStay Forgot Password & Reset Password Documentation

## 1. Architecture & Request Flow
1. **Forgot Password Request (`POST /api/auth/forgot-password`):**
   - Routed by `api-gateway` (`/api/auth/**` -> `lb://user-service`).
   - `AuthController` delegates to `PasswordResetService.requestPasswordReset(...)`.
   - Enforces per-email and per-IP sliding-window rate limiting (`PasswordResetRateLimiter`: default 5 requests / 15 minutes).
   - If the email exists: invalidates any previous active reset tokens for that user, generates a 32-byte `SecureRandom` URL-safe token, stores only its SHA-256 hex digest (`token_hash`) in `password_reset_tokens` with a **15-minute** expiry, and dispatches `${FRONTEND_BASE_URL}/reset-password?token=<rawToken>` via `notification-service` (`POST /api/notifications/email/password-reset`, Gmail SMTP).
   - Always returns HTTP `200 OK` with `"If an account exists for this email address, password reset instructions have been sent."` to prevent email enumeration.
2. **Reset Password Submission (`POST /api/auth/reset-password`):**
   - Validates `token`, `newPassword`, and `confirmPassword` match + password strength (`>= 8` chars with uppercase, lowercase, digit, special character).
   - Hashes the incoming token with SHA-256 and verifies it exists, is unused (`used = false`), and is not expired (`expiry_time > now`).
   - Updates `users.password` with `BCryptPasswordEncoder`, sets `users.password_updated_at`, marks the token `used = true`, and invalidates any other active tokens for the user.
   - `user-service`'s `JwtAuthenticationFilter` rejects any `user-service` JWT whose `iat` precedes `password_updated_at`. *(Downstream stateless microservices continue relying on JWT expiration unless they also query `user-service`.)*

---

## 2. Database Structure (`hospitality_user_db`)
Table `password_reset_tokens`:
- `id` (`BIGINT AUTO_INCREMENT PRIMARY KEY`)
- `user_id` (`BIGINT NOT NULL`, FK -> `users.user_id`, indexed `idx_prt_user_id`)
- `token_hash` (`VARCHAR(64) NOT NULL UNIQUE`, indexed `idx_prt_token_hash`)
- `expiry_time` (`TIMESTAMP NOT NULL`)
- `used` (`BOOLEAN NOT NULL DEFAULT FALSE`)
- `created_at` (`TIMESTAMP DEFAULT CURRENT_TIMESTAMP`)

Table `users` addition:
- `password_updated_at` (`TIMESTAMP NULL`)

---

## 3. Environment Variables
- `FRONTEND_BASE_URL` (default `http://localhost:5173`; `http://localhost:3001` in `docker-compose.yml`)
- `PASSWORD_RESET_MAX_REQUESTS` (default `5`)
- `PASSWORD_RESET_WINDOW_MINUTES` (default `15`)
- Existing Gmail SMTP vars in `notification-service`: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `NOTIFICATION_EMAIL_ENABLED`.

---

## 4. Testing With a Real Registered Gmail Account
1. Ensure `.env` (gitignored) has `MAIL_USERNAME`, `MAIL_PASSWORD` (16-char Gmail App Password), `MAIL_FROM`, and `NOTIFICATION_EMAIL_ENABLED=true`.
2. Start services (`docker compose up --build -d` or `.\run-all.ps1`).
3. Register or use a customer account whose registered email is your real Gmail address.
4. Open the Login page -> click **Forgot Password?** -> enter the registered Gmail address -> click **Send Reset Link**.
5. Open the email in Gmail, click the reset link (`/reset-password?token=...`), enter a strong new password + confirm password, and submit.
6. Sign in with the new password and verify the old password and old reset link are rejected.
