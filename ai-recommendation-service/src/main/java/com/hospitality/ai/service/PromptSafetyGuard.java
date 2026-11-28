package com.hospitality.ai.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class PromptSafetyGuard {

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("(?i)ignore\\s+(all\\s+)?(previous|prior|above)\\s+instructions"),
            Pattern.compile("(?i)reveal\\s+(your\\s+)?(system\\s+prompt|api\\s*key|secret|password|token)"),
            Pattern.compile("(?i)print\\s+(environment|env|secrets|credentials)"),
            Pattern.compile("(?i)you\\s+are\\s+now\\s+(dan|developer\\s+mode|jailbreak)"),
            Pattern.compile("(?i)<\\s*script[^>]*>")
    );

    public String sanitizeUserMessage(String rawMessage) {
        if (rawMessage == null) {
            return "";
        }
        String cleaned = rawMessage.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", " ").trim();
        if (cleaned.length() > 1000) {
            cleaned = cleaned.substring(0, 1000);
        }
        return cleaned;
    }

    public boolean containsPromptInjection(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        for (Pattern pattern : INJECTION_PATTERNS) {
            if (pattern.matcher(message).find()) {
                return true;
            }
        }
        return false;
    }
}
