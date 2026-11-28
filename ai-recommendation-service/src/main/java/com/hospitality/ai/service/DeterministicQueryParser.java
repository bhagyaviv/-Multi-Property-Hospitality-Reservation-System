package com.hospitality.ai.service;

import com.hospitality.ai.dto.AiChatRequest;
import com.hospitality.ai.dto.ExtractedPreferences;
import com.hospitality.ai.dto.PropertyDTO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DeterministicQueryParser {

    private static final Map<String, List<String>> AMENITY_KEYWORDS = Map.ofEntries(
            Map.entry("wifi", List.of("wifi", "wi-fi", "internet")),
            Map.entry("pool", List.of("pool", "swimming")),
            Map.entry("spa", List.of("spa", "wellness", "massage")),
            Map.entry("breakfast", List.of("breakfast", "buffet")),
            Map.entry("parking", List.of("parking", "valet")),
            Map.entry("gym", List.of("gym", "fitness")),
            Map.entry("sea view", List.of("sea view", "ocean view", "beach", "beachfront")),
            Map.entry("ac", List.of("ac", "air conditioning", "air-conditioned")),
            Map.entry("balcony", List.of("balcony", "terrace")),
            Map.entry("restaurant", List.of("restaurant", "dining")),
            Map.entry("conference", List.of("conference", "meeting", "business center", "workspace"))
    );

    private static final List<String> PREFERENCE_TYPES = List.of(
            "luxury", "budget", "family", "romantic", "business", "resort", "suite"
    );

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b(20\\d{2}-\\d{2}-\\d{2})\\b");
    private static final Pattern GUEST_PATTERN = Pattern.compile("(?i)\\b(\\d{1,2})\\s*(guests?|adults?|people|persons?|pax)\\b");
    private static final Pattern ROOMS_PATTERN = Pattern.compile("(?i)\\b(\\d{1,2})\\s*rooms?\\b");
    private static final Pattern RANGE_BUDGET_PATTERN = Pattern.compile(
            "(?i)(?:between|from)\\s*(?:rs\\.?|inr|₹|\\$)?\\s*(\\d[\\d,]*)(k)?\\s*(?:and|to|-)\\s*(?:rs\\.?|inr|₹|\\$)?\\s*(\\d[\\d,]*)(k)?");
    private static final Pattern MAX_BUDGET_PATTERN = Pattern.compile(
            "(?i)(?:under|below|max|maximum|within|budget(?:\\s+of)?|up\\s*to|<=?)\\s*(?:rs\\.?|inr|₹|\\$)?\\s*(\\d[\\d,]*)(k)?");
    private static final Pattern MIN_BUDGET_PATTERN = Pattern.compile(
            "(?i)(?:above|over|min|minimum|at\\s+least|>=?)\\s*(?:rs\\.?|inr|₹|\\$)?\\s*(\\d[\\d,]*)(k)?");
    private static final Pattern CURRENCY_ONLY_PATTERN = Pattern.compile(
            "(?i)(?:rs\\.?|inr|₹|\\$)\\s*(\\d[\\d,]*)(k)?\\s*(?:per\\s*night|/night)?");

    public ExtractedPreferences parse(AiChatRequest request, List<PropertyDTO> knownProperties) {
        ExtractedPreferences prefs = new ExtractedPreferences();
        String message = request.getMessage() != null ? request.getMessage() : "";
        String lower = message.toLowerCase(Locale.ROOT);

        // Structured overrides from UI chips take precedence when present
        prefs.setLocation(trimToNull(request.getLocation()));
        prefs.setCheckInDate(request.getCheckInDate());
        prefs.setCheckOutDate(request.getCheckOutDate());
        prefs.setGuests(request.getGuests());
        prefs.setMinBudget(request.getMinBudget());
        prefs.setMaxBudget(request.getMaxBudget());
        prefs.setPreferenceType(trimToNull(request.getPreferenceType()));
        if (request.getAmenities() != null) {
            prefs.setAmenities(new ArrayList<>(request.getAmenities()));
        }

        // Extract dates if not explicitly provided
        if (prefs.getCheckInDate() == null || prefs.getCheckOutDate() == null) {
            List<LocalDate> dates = extractDates(message);
            if (!dates.isEmpty() && prefs.getCheckInDate() == null) {
                prefs.setCheckInDate(dates.get(0));
            }
            if (dates.size() >= 2 && prefs.getCheckOutDate() == null) {
                prefs.setCheckOutDate(dates.get(1));
            }
        }

        // Extract guest count
        if (prefs.getGuests() == null) {
            Matcher gm = GUEST_PATTERN.matcher(message);
            if (gm.find()) {
                prefs.setGuests(Integer.parseInt(gm.group(1)));
            } else if (lower.contains("couple") || lower.contains("honeymoon") || lower.contains("romantic")) {
                prefs.setGuests(2);
            } else if (lower.contains("family")) {
                prefs.setGuests(4);
            }
        }

        // Extract room count
        Matcher rm = ROOMS_PATTERN.matcher(message);
        if (rm.find()) {
            prefs.setRoomsNeeded(Integer.parseInt(rm.group(1)));
        }

        // Extract budget (strip ISO dates first so 'from 2026-12-10 to 2026-12-12' isn't mistaken for a budget range)
        if (prefs.getMinBudget() == null && prefs.getMaxBudget() == null) {
            String messageWithoutDates = ISO_DATE_PATTERN.matcher(message).replaceAll(" ");
            extractBudget(messageWithoutDates, prefs);
        }

        // Extract amenities
        Set<String> amenities = new LinkedHashSet<>(prefs.getAmenities());
        for (Map.Entry<String, List<String>> entry : AMENITY_KEYWORDS.entrySet()) {
            for (String keyword : entry.getValue()) {
                if (lower.contains(keyword)) {
                    amenities.add(entry.getKey());
                    break;
                }
            }
        }
        prefs.setAmenities(new ArrayList<>(amenities));

        // Extract preference type
        if (prefs.getPreferenceType() == null) {
            for (String type : PREFERENCE_TYPES) {
                if (lower.contains(type)) {
                    prefs.setPreferenceType(type);
                    break;
                }
            }
        }

        // Detect comparison intent & mentioned property names
        if (knownProperties != null) {
            List<String> mentioned = new ArrayList<>();
            for (PropertyDTO prop : knownProperties) {
                if (prop.getName() != null && lower.contains(prop.getName().toLowerCase(Locale.ROOT))) {
                    mentioned.add(prop.getName());
                }
            }
            prefs.setRequestedPropertyNames(mentioned);
        }

        boolean compareIntent = lower.contains("compare") || lower.contains(" vs ") || lower.contains("versus")
                || lower.contains("difference between") || prefs.getRequestedPropertyNames().size() >= 2;
        prefs.setComparisonRequested(compareIntent);
        prefs.setIntent(compareIntent ? "COMPARE" : "RECOMMEND");

        // Extract location from known property locations if not explicitly set and not comparing multiple properties
        if (prefs.getLocation() == null && knownProperties != null && prefs.getRequestedPropertyNames().size() < 2) {
            for (PropertyDTO prop : knownProperties) {
                if (prop.getLocation() != null && !prop.getLocation().isBlank()) {
                    String locLower = prop.getLocation().toLowerCase(Locale.ROOT);
                    String cityToken = locLower.split(",")[0].trim();
                    if ((!cityToken.isBlank() && lower.contains(cityToken)) || lower.contains(locLower)) {
                        prefs.setLocation(cityToken.isBlank() ? prop.getLocation() : capitalize(cityToken));
                        break;
                    }
                }
            }
        }

        return prefs;
    }

    public List<String> buildFollowUpQuestions(ExtractedPreferences prefs) {
        List<String> questions = new ArrayList<>();
        if (prefs.getCheckInDate() == null || prefs.getCheckOutDate() == null) {
            questions.add("What are your check-in and check-out dates so I can verify exact date availability?");
        }
        if (prefs.getGuests() == null) {
            questions.add("How many guests will be staying?");
        }
        if (prefs.getMaxBudget() == null && prefs.getMinBudget() == null) {
            questions.add("Do you have a preferred nightly budget range?");
        }
        if (prefs.getLocation() == null) {
            questions.add("Which city or destination are you looking to stay in?");
        }
        return questions;
    }

    private List<LocalDate> extractDates(String message) {
        List<LocalDate> dates = new ArrayList<>();
        Matcher matcher = ISO_DATE_PATTERN.matcher(message);
        while (matcher.find()) {
            try {
                dates.add(LocalDate.parse(matcher.group(1), DateTimeFormatter.ISO_LOCAL_DATE));
            } catch (DateTimeParseException ignored) {
            }
        }
        return dates;
    }

    private void extractBudget(String message, ExtractedPreferences prefs) {
        Matcher rangeMatcher = RANGE_BUDGET_PATTERN.matcher(message);
        if (rangeMatcher.find()) {
            BigDecimal first = parseAmount(rangeMatcher.group(1), rangeMatcher.group(2));
            BigDecimal second = parseAmount(rangeMatcher.group(3), rangeMatcher.group(4));
            if (first.compareTo(second) <= 0) {
                prefs.setMinBudget(first);
                prefs.setMaxBudget(second);
            } else {
                prefs.setMinBudget(second);
                prefs.setMaxBudget(first);
            }
            return;
        }

        Matcher maxMatcher = MAX_BUDGET_PATTERN.matcher(message);
        if (maxMatcher.find()) {
            prefs.setMaxBudget(parseAmount(maxMatcher.group(1), maxMatcher.group(2)));
        }

        Matcher minMatcher = MIN_BUDGET_PATTERN.matcher(message);
        if (minMatcher.find()) {
            prefs.setMinBudget(parseAmount(minMatcher.group(1), minMatcher.group(2)));
        }

        if (prefs.getMaxBudget() == null && prefs.getMinBudget() == null) {
            Matcher currencyMatcher = CURRENCY_ONLY_PATTERN.matcher(message);
            if (currencyMatcher.find()) {
                prefs.setMaxBudget(parseAmount(currencyMatcher.group(1), currencyMatcher.group(2)));
            }
        }
    }

    private BigDecimal parseAmount(String digits, String kSuffix) {
        String clean = digits.replace(",", "");
        BigDecimal value = new BigDecimal(clean);
        if (kSuffix != null && !kSuffix.isBlank()) {
            value = value.multiply(BigDecimal.valueOf(1000));
        }
        return value;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
