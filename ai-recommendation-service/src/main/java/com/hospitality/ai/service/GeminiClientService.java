package com.hospitality.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.ai.dto.ExtractedPreferences;
import com.hospitality.ai.dto.RecommendationItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class GeminiClientService {

    private static final Logger log = LoggerFactory.getLogger(GeminiClientService.class);
    private static final String GEMINI_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s";

    private final RestTemplate externalRestTemplate;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final boolean enabled;

    public GeminiClientService(
            @Qualifier("externalRestTemplate") RestTemplate externalRestTemplate,
            ObjectMapper objectMapper,
            @Value("${ai.gemini.api-key:}") String apiKey,
            @Value("${ai.gemini.model:gemini-2.0-flash}") String model,
            @Value("${ai.gemini.enabled:true}") boolean enabled) {
        this.externalRestTemplate = externalRestTemplate;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model != null && !model.isBlank() ? model.trim() : "gemini-2.0-flash";
        this.enabled = enabled;
    }

    public boolean isConfigured() {
        return enabled && !apiKey.isBlank();
    }

    public String getModelName() {
        return model;
    }

    /**
     * Attempts to enrich parsed preferences using Gemini. Returns empty if not configured,
     * timed out, or malformed so caller can seamlessly use deterministic parsing.
     */
    public Optional<ExtractedPreferences> extractPreferencesWithAi(String sanitizedUserMessage, List<String> knownLocations) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            String prompt = "Extract hotel search preferences from the user query below as strict JSON only "
                    + "(no markdown fences). Fields: location (string or null), minBudget (number or null), "
                    + "maxBudget (number or null), checkInDate (yyyy-MM-dd or null), checkOutDate (yyyy-MM-dd or null), "
                    + "guests (integer or null), amenities (array of lowercase strings), "
                    + "preferenceType (luxury|budget|family|romantic|business|resort|suite or null), "
                    + "comparisonRequested (boolean). Known GrandStay locations: " + knownLocations
                    + "\nUser query: " + sanitizedUserMessage;

            String text = callGemini(prompt);
            if (text == null || text.isBlank()) {
                return Optional.empty();
            }
            String jsonText = stripCodeFences(text);
            JsonNode node = objectMapper.readTree(jsonText);
            ExtractedPreferences prefs = new ExtractedPreferences();
            if (node.hasNonNull("location")) {
                prefs.setLocation(node.get("location").asText());
            }
            if (node.hasNonNull("minBudget") && node.get("minBudget").isNumber()) {
                prefs.setMinBudget(BigDecimal.valueOf(node.get("minBudget").asDouble()));
            }
            if (node.hasNonNull("maxBudget") && node.get("maxBudget").isNumber()) {
                prefs.setMaxBudget(BigDecimal.valueOf(node.get("maxBudget").asDouble()));
            }
            if (node.hasNonNull("checkInDate")) {
                prefs.setCheckInDate(LocalDate.parse(node.get("checkInDate").asText()));
            }
            if (node.hasNonNull("checkOutDate")) {
                prefs.setCheckOutDate(LocalDate.parse(node.get("checkOutDate").asText()));
            }
            if (node.hasNonNull("guests") && node.get("guests").isInt()) {
                prefs.setGuests(node.get("guests").asInt());
            }
            if (node.has("amenities") && node.get("amenities").isArray()) {
                List<String> amenities = new ArrayList<>();
                node.get("amenities").forEach(a -> {
                    if (a.isTextual()) {
                        amenities.add(a.asText().toLowerCase(Locale.ROOT));
                    }
                });
                prefs.setAmenities(amenities);
            }
            if (node.hasNonNull("preferenceType")) {
                prefs.setPreferenceType(node.get("preferenceType").asText());
            }
            if (node.has("comparisonRequested")) {
                prefs.setComparisonRequested(node.get("comparisonRequested").asBoolean(false));
            }
            return Optional.of(prefs);
        } catch (Exception ex) {
            log.warn("Gemini preference extraction failed, using deterministic fallback: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Generates a concise grounded summary from verified GrandStay recommendations only.
     */
    public Optional<String> generateGroundedSummary(String userMessage, List<RecommendationItem> items) {
        if (!isConfigured() || items == null || items.isEmpty()) {
            return Optional.empty();
        }
        try {
            StringBuilder context = new StringBuilder();
            for (RecommendationItem item : items) {
                context.append(String.format(
                        "- Property: %s (%s), Room: %s #%s, Price/night: %s, Capacity: %d, Status: %s, Reasons: %s%n",
                        item.getPropertyName(), item.getLocation(), item.getRoomType(),
                        item.getRoomNumber(), item.getPricePerNight(), item.getCapacity(),
                        item.getAvailabilityStatus(), String.join("; ", item.getMatchReasons())));
            }
            String prompt = "You are GrandStay AI Travel Assistant. Summarize the verified hotel recommendations "
                    + "below in 2-3 helpful sentences. STRICT RULES: Use ONLY the facts provided below. "
                    + "Do NOT invent prices, amenities, ratings, addresses, or availability.\n"
                    + "User request: " + userMessage + "\nVerified results:\n" + context;

            String text = callGemini(prompt);
            if (text == null || text.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(text.trim());
        } catch (Exception ex) {
            log.warn("Gemini summary generation failed, using deterministic summary: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String callGemini(String prompt) {
        String url = String.format(GEMINI_URL_TEMPLATE, model, apiKey);
        Map<String, Object> body = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(Map.of("text", prompt)))
                ),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "maxOutputTokens", 512
                )
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        ResponseEntity<JsonNode> response = externalRestTemplate.exchange(url, HttpMethod.POST, entity, JsonNode.class);
        JsonNode root = response.getBody();
        if (root == null) {
            return null;
        }
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            return null;
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            return null;
        }
        return parts.get(0).path("text").asText(null);
    }

    private String stripCodeFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }
}
