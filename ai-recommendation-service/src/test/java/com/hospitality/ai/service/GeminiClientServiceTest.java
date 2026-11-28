package com.hospitality.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.ai.dto.ExtractedPreferences;
import com.hospitality.ai.dto.RecommendationItem;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiClientServiceTest {

    @Test
    void extractsPreferencesFromGeminiJsonAndStripsCodeFences() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        GeminiClientService service = new GeminiClientService(
                restTemplate, new ObjectMapper(), "test-key", "gemini-2.0-flash", true);

        String geminiResponse = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "```json\\n{\\"location\\":\\"Goa\\",\\"maxBudget\\":12000,\\"guests\\":2,\\"amenities\\":[\\"pool\\",\\"wifi\\"],\\"comparisonRequested\\":false}\\n```"
                      }]
                    }
                  }]
                }
                """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=test-key"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(geminiResponse, MediaType.APPLICATION_JSON));

        Optional<ExtractedPreferences> prefs = service.extractPreferencesWithAi("Beach stay in Goa", List.of("Goa"));

        server.verify();
        assertThat(prefs).isPresent();
        assertThat(prefs.get().getLocation()).isEqualTo("Goa");
        assertThat(prefs.get().getMaxBudget()).isEqualByComparingTo(BigDecimal.valueOf(12000));
        assertThat(prefs.get().getGuests()).isEqualTo(2);
        assertThat(prefs.get().getAmenities()).containsExactly("pool", "wifi");
    }

    @Test
    void fallsBackGracefullyOnGeminiServerErrorOrMalformedResponse() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        GeminiClientService service = new GeminiClientService(
                restTemplate, new ObjectMapper(), "test-key", "gemini-2.0-flash", true);

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=test-key"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        Optional<ExtractedPreferences> prefs = service.extractPreferencesWithAi("Stay in Goa", List.of("Goa"));
        assertThat(prefs).isEmpty();

        RecommendationItem item = new RecommendationItem();
        item.setPropertyName("Azure Bay Resort");
        item.setLocation("Goa");
        item.setRoomType("Deluxe");
        item.setRoomNumber("101");
        item.setPricePerNight(BigDecimal.valueOf(8000));
        item.setCapacity(2);
        item.setAvailabilityStatus("AVAILABLE");
        item.setMatchReasons(List.of("Located in Goa"));

        server.reset();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=test-key"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Azure Bay Resort in Goa is available at 8000/night.\"}]}}]}", MediaType.APPLICATION_JSON));

        Optional<String> summary = service.generateGroundedSummary("Goa", List.of(item));
        assertThat(summary).contains("Azure Bay Resort in Goa is available at 8000/night.");
    }
}
