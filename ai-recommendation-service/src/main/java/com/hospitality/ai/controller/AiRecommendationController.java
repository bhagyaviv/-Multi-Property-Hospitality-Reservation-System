package com.hospitality.ai.controller;

import com.hospitality.ai.dto.AiChatRequest;
import com.hospitality.ai.dto.AiChatResponse;
import com.hospitality.ai.dto.CompareRequest;
import com.hospitality.ai.security.SecurityUtils;
import com.hospitality.ai.service.GeminiClientService;
import com.hospitality.ai.service.RateLimiterService;
import com.hospitality.ai.service.RecommendationEngineService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiRecommendationController {

    private final RecommendationEngineService recommendationEngineService;
    private final RateLimiterService rateLimiterService;
    private final GeminiClientService geminiClientService;

    public AiRecommendationController(
            RecommendationEngineService recommendationEngineService,
            RateLimiterService rateLimiterService,
            GeminiClientService geminiClientService) {
        this.recommendationEngineService = recommendationEngineService;
        this.rateLimiterService = rateLimiterService;
        this.geminiClientService = geminiClientService;
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(@Valid @RequestBody AiChatRequest request) {
        String userKey = resolveRateLimitKey();
        rateLimiterService.checkAndRecord(userKey);
        return ResponseEntity.ok(recommendationEngineService.recommend(request));
    }

    @PostMapping("/compare")
    public ResponseEntity<AiChatResponse> compare(@Valid @RequestBody CompareRequest request) {
        String userKey = resolveRateLimitKey();
        rateLimiterService.checkAndRecord(userKey);
        return ResponseEntity.ok(recommendationEngineService.compareProperties(request));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "ai-recommendation-service");
        body.put("geminiConfigured", geminiClientService.isConfigured());
        body.put("model", geminiClientService.getModelName());
        body.put("mode", geminiClientService.isConfigured() ? "GEMINI_WITH_FALLBACK" : "DETERMINISTIC_FALLBACK");
        return ResponseEntity.ok(body);
    }

    private String resolveRateLimitKey() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId != null) {
            return "user-" + userId;
        }
        var user = SecurityUtils.getCurrentUser();
        return user != null && user.email() != null ? user.email() : "authenticated-user";
    }
}
