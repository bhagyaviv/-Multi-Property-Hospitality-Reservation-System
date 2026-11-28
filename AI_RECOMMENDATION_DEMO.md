# GrandStay AI Travel & Hotel Recommendation Assistant — Demo Guide

## 1. Prerequisites
- MySQL running with GrandStay databases (`property_db`, `room_db`, `booking_db`, `user_db`, `notification_db`).
- Optional: Set `GEMINI_API_KEY` in `.env` (gitignored) to enable Gemini enrichment; if omitted, the assistant runs in deterministic catalog mode automatically.
- Build and launch all services:
  ```powershell
  mvn package -DskipTests
  .\run-all.ps1
  ```

## 2. Live UI Walkthrough
1. Open the React frontend at `http://localhost:5173`.
2. Sign in with an existing customer account (or register a new account).
3. Click **AI Assistant** in the top navigation bar.
4. Try one of the quick prompts or enter your own, for example:
   - `"Find an available room under ₹12000 for 2 guests from 2026-12-10 to 2026-12-12"`
5. Inspect the returned recommendation cards:
   - Verified nightly rate & total stay estimate
   - Match score & explanation reasons
   - Live availability badge
6. Click **Select & Book** on a recommended room:
   - You are taken to the **BookingModal** with the room and dates pre-filled.
   - Review the booking details and click **Confirm & Proceed to Payment** to enter the normal GrandStay payment countdown and email confirmation flow.
7. Select 2–3 properties in the **Compare (2-3)** bar and click **Compare Selected** to view the side-by-side comparison table (price range, available rooms, pros, and cons).
