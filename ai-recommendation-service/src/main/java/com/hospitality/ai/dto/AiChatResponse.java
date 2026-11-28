package com.hospitality.ai.dto;

import java.util.ArrayList;
import java.util.List;

public class AiChatResponse {
    private String reply;
    private String providerMode; // GEMINI or DETERMINISTIC_FALLBACK
    private boolean availabilityVerified;
    private List<String> warnings = new ArrayList<>();
    private List<String> followUpQuestions = new ArrayList<>();
    private ExtractedPreferences extractedPreferences;
    private List<RecommendationItem> recommendations = new ArrayList<>();
    private List<PropertyComparisonItem> comparisons = new ArrayList<>();

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public String getProviderMode() {
        return providerMode;
    }

    public void setProviderMode(String providerMode) {
        this.providerMode = providerMode;
    }

    public boolean isAvailabilityVerified() {
        return availabilityVerified;
    }

    public void setAvailabilityVerified(boolean availabilityVerified) {
        this.availabilityVerified = availabilityVerified;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings != null ? warnings : new ArrayList<>();
    }

    public List<String> getFollowUpQuestions() {
        return followUpQuestions;
    }

    public void setFollowUpQuestions(List<String> followUpQuestions) {
        this.followUpQuestions = followUpQuestions != null ? followUpQuestions : new ArrayList<>();
    }

    public ExtractedPreferences getExtractedPreferences() {
        return extractedPreferences;
    }

    public void setExtractedPreferences(ExtractedPreferences extractedPreferences) {
        this.extractedPreferences = extractedPreferences;
    }

    public List<RecommendationItem> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<RecommendationItem> recommendations) {
        this.recommendations = recommendations != null ? recommendations : new ArrayList<>();
    }

    public List<PropertyComparisonItem> getComparisons() {
        return comparisons;
    }

    public void setComparisons(List<PropertyComparisonItem> comparisons) {
        this.comparisons = comparisons != null ? comparisons : new ArrayList<>();
    }
}
