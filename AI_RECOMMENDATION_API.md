# GrandStay AI Recommendation Assistant — API Reference

All endpoints are routed through the API Gateway at `http://localhost:8090` and require a valid `Authorization: Bearer <token>` header.

---

## 1. `POST /api/ai/chat`
Processes a conversational travel/hotel recommendation query and returns grounded room recommendations, optional property comparisons, warnings, and follow-up questions.

### Request Body (`application/json`)
```json
{
  "message": "Find an available luxury room in Goa under ₹12000 for 2 guests from 2026-12-10 to 2026-12-12 with pool and wifi",
  "location": "Goa",
  "checkInDate": "2026-12-10",
  "checkOutDate": "2026-12-12",
  "guests": 2,
  "minBudget": null,
  "maxBudget": 12000,
  "amenities": ["pool", "wifi"],
  "preferenceType": "luxury"
}
```
- `message` (required, non-blank, max 1000 chars)
- All structured filter fields are optional and override/complement NLP-extracted preferences.

### Response (`200 OK`)
```json
{
  "reply": "I found 1 matching GrandStay option(s)...",
  "providerMode": "DETERMINISTIC_FALLBACK",
  "availabilityVerified": true,
  "warnings": [],
  "followUpQuestions": [],
  "extractedPreferences": {
    "location": "Goa",
    "maxBudget": 12000,
    "checkInDate": "2026-12-10",
    "checkOutDate": "2026-12-12",
    "guests": 2,
    "amenities": ["pool", "wifi"],
    "preferenceType": "luxury",
    "comparisonRequested": false,
    "intent": "RECOMMEND"
  },
  "recommendations": [
    {
      "propertyId": 1,
      "propertyName": "GrandStay Goa Beach Resort",
      "location": "Goa",
      "roomId": 101,
      "roomNumber": "101",
      "roomType": "Deluxe Sea View",
      "pricePerNight": 8500.00,
      "estimatedTotalPrice": 17000.00,
      "nights": 2,
      "capacity": 2,
      "availabilityStatus": "AVAILABLE",
      "availableForDates": true,
      "availabilityVerified": true,
      "matchScore": 95,
      "matchedAmenities": ["pool", "wifi"],
      "matchReasons": ["Located in Goa", "Within your budget at 8500.00/night"],
      "whyRecommended": "Located in Goa • Within your budget at 8500.00/night"
    }
  ],
  "comparisons": []
}
```

---

## 2. `POST /api/ai/compare`
Compares 2 to 3 GrandStay properties side-by-side using live room pricing, capacity, availability, and extracted amenities.

### Request Body (`application/json`)
```json
{
  "propertyIds": [1, 2],
  "checkInDate": "2026-12-10",
  "checkOutDate": "2026-12-12",
  "guests": 2
}
```

### Response (`200 OK`)
Returns `comparisons[]` containing `propertyId`, `propertyName`, `location`, `minPricePerNight`, `maxPricePerNight`, `availableRoomCount`, `maxRoomCapacity`, `roomTypes`, `detectedAmenities`, `pros`, `cons`, and `bestMatchingRoomId`.

---

## 3. `GET /api/ai/status`
Returns service health and active AI provider mode (`GEMINI_WITH_FALLBACK` or `DETERMINISTIC_FALLBACK`).

---

## 4. Error Responses
- `400 Bad Request`: Blank message, invalid date range (`checkOutDate <= checkInDate`), negative/inverted budget, or fewer than 2 properties for comparison.
- `401 Unauthorized`: Missing, expired, or tampered JWT token.
- `429 Too Many Requests`: Per-user rate limit exceeded.
