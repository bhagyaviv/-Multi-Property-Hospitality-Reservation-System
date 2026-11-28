package com.hospitality.ai.service;

import com.hospitality.ai.dto.AiChatRequest;
import com.hospitality.ai.dto.ExtractedPreferences;
import com.hospitality.ai.dto.PropertyDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicQueryParserTest {

    private final DeterministicQueryParser parser = new DeterministicQueryParser();

    @Test
    void parsesLocationBudgetDatesGuestsAndAmenities() {
        List<PropertyDTO> props = List.of(
                new PropertyDTO(1L, "GrandStay Goa Beach Resort", "Goa, India", "Pool, Spa, WiFi, Sea View", "contact@grandstay.com")
        );
        AiChatRequest request = new AiChatRequest();
        request.setMessage("Find a luxury room in Goa under ₹12k for 2 guests from 2026-12-10 to 2026-12-12 with pool and wifi");

        ExtractedPreferences prefs = parser.parse(request, props);

        assertThat(prefs.getLocation()).isEqualToIgnoringCase("Goa");
        assertThat(prefs.getMaxBudget()).isEqualByComparingTo(BigDecimal.valueOf(12000));
        assertThat(prefs.getGuests()).isEqualTo(2);
        assertThat(prefs.getCheckInDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(prefs.getCheckOutDate()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(prefs.getAmenities()).contains("pool", "wifi");
        assertThat(prefs.getPreferenceType()).isEqualTo("luxury");
    }

    @Test
    void detectsComparisonIntentAndMissingInfoFollowUps() {
        List<PropertyDTO> props = List.of(
                new PropertyDTO(1L, "GrandStay Goa", "Goa", "Pool", "a@b.com"),
                new PropertyDTO(2L, "GrandStay Mumbai", "Mumbai", "Gym", "a@b.com")
        );
        AiChatRequest request = new AiChatRequest();
        request.setMessage("Compare GrandStay Goa vs GrandStay Mumbai");

        ExtractedPreferences prefs = parser.parse(request, props);
        List<String> followUps = parser.buildFollowUpQuestions(prefs);

        assertThat(prefs.isComparisonRequested()).isTrue();
        assertThat(prefs.getIntent()).isEqualTo("COMPARE");
        assertThat(prefs.getRequestedPropertyNames()).containsExactly("GrandStay Goa", "GrandStay Mumbai");
        assertThat(followUps).hasSize(4);
    }
}
