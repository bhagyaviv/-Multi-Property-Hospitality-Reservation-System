package com.hospitality.ai.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.ai.dto.AiChatRequest;
import com.hospitality.ai.dto.AiChatResponse;
import com.hospitality.ai.dto.CompareRequest;
import com.hospitality.ai.exception.RateLimitExceededException;
import com.hospitality.ai.security.JwtAuthenticationFilter;
import com.hospitality.ai.security.JwtUtils;
import com.hospitality.ai.security.SecurityConfig;
import com.hospitality.ai.service.GeminiClientService;
import com.hospitality.ai.service.RateLimiterService;
import com.hospitality.ai.service.RecommendationEngineService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AiRecommendationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtils.class})
@TestPropertySource(properties = {
        "jwt.secret=HospitalityMicroservicesSecretKeyForJWTTokenGenerationAndValidation2024!",
        "jwt.expiration=86400000"
})
class AiRecommendationControllerTest {

    private static final String SECRET = "HospitalityMicroservicesSecretKeyForJWTTokenGenerationAndValidation2024!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RecommendationEngineService recommendationEngineService;

    @MockBean
    private RateLimiterService rateLimiterService;

    @MockBean
    private GeminiClientService geminiClientService;

    private String validToken(Long userId, String email, String role) {
        return Jwts.builder()
                .setSubject(email)
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600_000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    private String expiredToken() {
        return Jwts.builder()
                .setSubject("alice@example.com")
                .claim("userId", 1L)
                .claim("role", "CUSTOMER")
                .setIssuedAt(new Date(System.currentTimeMillis() - 7200_000L))
                .setExpiration(new Date(System.currentTimeMillis() - 3600_000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void rejectsMissingExpiredAndTamperedJwt() throws Exception {
        AiChatRequest req = new AiChatRequest();
        req.setMessage("Hotels in Goa");
        String body = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + expiredToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + validToken(1L, "alice@example.com", "CUSTOMER") + "tampered")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allowsAuthenticatedCustomerChatAndCompare() throws Exception {
        doNothing().when(rateLimiterService).checkAndRecord(anyString());
        AiChatResponse mockResp = new AiChatResponse();
        mockResp.setReply("Top pick: GrandStay Goa");
        mockResp.setProviderMode("DETERMINISTIC_FALLBACK");
        mockResp.setAvailabilityVerified(true);

        when(recommendationEngineService.recommend(any(AiChatRequest.class))).thenReturn(mockResp);
        when(recommendationEngineService.compareProperties(any(CompareRequest.class))).thenReturn(mockResp);
        when(geminiClientService.isConfigured()).thenReturn(false);
        when(geminiClientService.getModelName()).thenReturn("gemini-2.0-flash");

        AiChatRequest chatReq = new AiChatRequest();
        chatReq.setMessage("Luxury stay in Goa under ₹12000");

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + validToken(7L, "alice@example.com", "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(chatReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Top pick: GrandStay Goa"));

        CompareRequest compareReq = new CompareRequest();
        compareReq.setPropertyIds(List.of(1L, 2L));

        mockMvc.perform(post("/api/ai/compare")
                        .header("Authorization", "Bearer " + validToken(7L, "alice@example.com", "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(compareReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availabilityVerified").value(true));

        mockMvc.perform(get("/api/ai/status")
                        .header("Authorization", "Bearer " + validToken(7L, "alice@example.com", "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("ai-recommendation-service"));
    }

    @Test
    void returns400ForBlankMessageAnd429WhenRateLimited() throws Exception {
        AiChatRequest blank = new AiChatRequest();
        blank.setMessage("   ");

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + validToken(7L, "alice@example.com", "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blank)))
                .andExpect(status().isBadRequest());

        doThrow(new RateLimitExceededException("Too many AI requests"))
                .when(rateLimiterService).checkAndRecord(anyString());

        AiChatRequest valid = new AiChatRequest();
        valid.setMessage("Hotels in Goa");

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + validToken(7L, "alice@example.com", "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isTooManyRequests());
    }
}
