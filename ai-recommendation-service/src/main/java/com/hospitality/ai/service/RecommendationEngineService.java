package com.hospitality.ai.service;

import com.hospitality.ai.dto.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecommendationEngineService {

    private static final List<String> KNOWN_AMENITY_TAGS = List.of(
            "wifi", "pool", "spa", "breakfast", "parking", "gym",
            "sea view", "ac", "balcony", "restaurant", "conference"
    );

    private final BackendCatalogClient catalogClient;
    private final DeterministicQueryParser queryParser;
    private final GeminiClientService geminiClientService;
    private final PromptSafetyGuard safetyGuard;

    public RecommendationEngineService(
            BackendCatalogClient catalogClient,
            DeterministicQueryParser queryParser,
            GeminiClientService geminiClientService,
            PromptSafetyGuard safetyGuard) {
        this.catalogClient = catalogClient;
        this.queryParser = queryParser;
        this.geminiClientService = geminiClientService;
        this.safetyGuard = safetyGuard;
    }

    public AiChatResponse recommend(AiChatRequest request) {
        String sanitizedMessage = safetyGuard.sanitizeUserMessage(request.getMessage());
        if (safetyGuard.containsPromptInjection(sanitizedMessage)) {
            AiChatResponse blocked = new AiChatResponse();
            blocked.setProviderMode("DETERMINISTIC_FALLBACK");
            blocked.setAvailabilityVerified(false);
            blocked.setReply("I can only help you discover, compare, and select GrandStay hotels and rooms using verified catalog data.");
            blocked.getWarnings().add("Unsafe or out-of-scope instruction ignored.");
            return blocked;
        }

        validateRequestConstraints(request.getCheckInDate(), request.getCheckOutDate(),
                request.getMinBudget(), request.getMaxBudget(), request.getGuests());

        List<PropertyDTO> properties = catalogClient.fetchAllProperties();
        List<RoomDTO> rooms = catalogClient.fetchAllRooms();

        ExtractedPreferences prefs = queryParser.parse(request, properties);
        boolean usedGemini = false;

        if (geminiClientService.isConfigured()) {
            List<String> locations = properties.stream()
                    .map(PropertyDTO::getLocation)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            Optional<ExtractedPreferences> aiPrefs = geminiClientService.extractPreferencesWithAi(sanitizedMessage, locations);
            if (aiPrefs.isPresent()) {
                mergePreferences(prefs, aiPrefs.get());
                usedGemini = true;
            }
        }

        validateRequestConstraints(prefs.getCheckInDate(), prefs.getCheckOutDate(),
                prefs.getMinBudget(), prefs.getMaxBudget(), prefs.getGuests());

        if (properties.isEmpty() || rooms.isEmpty()) {
            AiChatResponse emptyCatalog = new AiChatResponse();
            emptyCatalog.setProviderMode(usedGemini ? "GEMINI" : "DETERMINISTIC_FALLBACK");
            emptyCatalog.setAvailabilityVerified(false);
            emptyCatalog.setExtractedPreferences(prefs);
            emptyCatalog.setReply("No GrandStay properties or rooms could be loaded from the catalog services right now. Please try again shortly.");
            emptyCatalog.getWarnings().add("Live property or room catalog is currently unavailable.");
            return emptyCatalog;
        }

        Map<Long, PropertyDTO> propertyMap = properties.stream()
                .filter(p -> p.getPropertyId() != null)
                .collect(Collectors.toMap(PropertyDTO::getPropertyId, p -> p, (a, b) -> a));

        boolean hasDates = prefs.getCheckInDate() != null && prefs.getCheckOutDate() != null;
        List<Long> allRoomIds = rooms.stream().map(RoomDTO::getRoomId).filter(Objects::nonNull).toList();
        BackendCatalogClient.AvailabilityResult availabilityResult = hasDates
                ? catalogClient.checkBatchAvailability(allRoomIds, prefs.getCheckInDate(), prefs.getCheckOutDate())
                : new BackendCatalogClient.AvailabilityResult(true, Map.of());

        int nights = hasDates
                ? (int) Math.max(1, ChronoUnit.DAYS.between(prefs.getCheckInDate(), prefs.getCheckOutDate()))
                : 1;

        List<RecommendationItem> scored = new ArrayList<>();
        for (RoomDTO room : rooms) {
            if (!"AVAILABLE".equalsIgnoreCase(room.getAvailabilityStatus())) {
                continue;
            }
            PropertyDTO prop = propertyMap.get(room.getPropertyId());
            if (prop == null) {
                continue;
            }
            if (hasDates && availabilityResult.verified()) {
                Boolean availableForDates = availabilityResult.roomAvailability().get(room.getRoomId());
                if (Boolean.FALSE.equals(availableForDates)) {
                    continue;
                }
            }
            RecommendationItem item = scoreRoom(prop, room, prefs, nights, hasDates, availabilityResult);
            if (item != null) {
                scored.add(item);
            }
        }

        scored.sort(Comparator.comparingInt(RecommendationItem::getMatchScore).reversed()
                .thenComparing(RecommendationItem::getPricePerNight, Comparator.nullsLast(Comparator.naturalOrder())));

        List<RecommendationItem> topRecommendations = scored.stream().limit(5).toList();

        List<PropertyComparisonItem> comparisons = List.of();
        if (prefs.isComparisonRequested()) {
            comparisons = buildComparisonsFromPreferences(properties, rooms, prefs, availabilityResult, hasDates);
        }

        AiChatResponse response = new AiChatResponse();
        response.setExtractedPreferences(prefs);
        response.setRecommendations(topRecommendations);
        response.setComparisons(comparisons);
        response.setFollowUpQuestions(queryParser.buildFollowUpQuestions(prefs));

        boolean availabilityVerified = !hasDates || availabilityResult.verified();
        response.setAvailabilityVerified(availabilityVerified);
        if (hasDates && !availabilityResult.verified()) {
            response.getWarnings().add("Live date availability could not be verified with booking-service right now; please confirm availability before payment.");
        }

        String summary = buildReply(sanitizedMessage, prefs, topRecommendations, comparisons, availabilityVerified);
        if (geminiClientService.isConfigured() && !topRecommendations.isEmpty()) {
            Optional<String> aiSummary = geminiClientService.generateGroundedSummary(sanitizedMessage, topRecommendations);
            if (aiSummary.isPresent()) {
                summary = aiSummary.get();
                usedGemini = true;
            }
        }
        response.setReply(summary);
        response.setProviderMode(usedGemini ? "GEMINI" : "DETERMINISTIC_FALLBACK");
        return response;
    }

    public AiChatResponse compareProperties(CompareRequest request) {
        validateRequestConstraints(request.getCheckInDate(), request.getCheckOutDate(), null, null, request.getGuests());

        List<PropertyDTO> properties = catalogClient.fetchAllProperties();
        List<RoomDTO> rooms = catalogClient.fetchAllRooms();
        Map<Long, PropertyDTO> propertyMap = properties.stream()
                .filter(p -> p.getPropertyId() != null)
                .collect(Collectors.toMap(PropertyDTO::getPropertyId, p -> p, (a, b) -> a));

        List<PropertyDTO> selected = new ArrayList<>();
        for (Long id : request.getPropertyIds()) {
            PropertyDTO prop = propertyMap.get(id);
            if (prop != null) {
                selected.add(prop);
            }
        }
        if (selected.size() < 2) {
            throw new IllegalArgumentException("At least two valid GrandStay properties are required for comparison.");
        }

        boolean hasDates = request.getCheckInDate() != null && request.getCheckOutDate() != null;
        List<Long> roomIds = rooms.stream().map(RoomDTO::getRoomId).filter(Objects::nonNull).toList();
        BackendCatalogClient.AvailabilityResult availabilityResult = hasDates
                ? catalogClient.checkBatchAvailability(roomIds, request.getCheckInDate(), request.getCheckOutDate())
                : new BackendCatalogClient.AvailabilityResult(true, Map.of());

        List<PropertyComparisonItem> comparisons = buildComparisonItems(selected, rooms, request.getGuests(), availabilityResult, hasDates);

        AiChatResponse response = new AiChatResponse();
        response.setProviderMode("DETERMINISTIC_FALLBACK");
        response.setAvailabilityVerified(!hasDates || availabilityResult.verified());
        if (hasDates && !availabilityResult.verified()) {
            response.getWarnings().add("Live date availability could not be verified with booking-service.");
        }
        response.setComparisons(comparisons);
        response.setReply("Here is a side-by-side comparison of the selected GrandStay properties using verified room rates, capacities, and amenities.");
        return response;
    }

    private RecommendationItem scoreRoom(
            PropertyDTO prop,
            RoomDTO room,
            ExtractedPreferences prefs,
            int nights,
            boolean hasDates,
            BackendCatalogClient.AvailabilityResult availabilityResult) {

        String combinedText = ((prop.getName() != null ? prop.getName() : "") + " "
                + (prop.getLocation() != null ? prop.getLocation() : "") + " "
                + (prop.getDescription() != null ? prop.getDescription() : "") + " "
                + (room.getRoomType() != null ? room.getRoomType() : "")).toLowerCase(Locale.ROOT);

        // Hard filters for strict user constraints
        if (prefs.getLocation() != null) {
            String loc = prefs.getLocation().toLowerCase(Locale.ROOT);
            String propLoc = prop.getLocation() != null ? prop.getLocation().toLowerCase(Locale.ROOT) : "";
            String propName = prop.getName() != null ? prop.getName().toLowerCase(Locale.ROOT) : "";
            if (!propLoc.contains(loc) && !propName.contains(loc)) {
                return null;
            }
        }

        if (prefs.getGuests() != null && room.getCapacity() != null && room.getCapacity() < prefs.getGuests()) {
            return null;
        }

        BigDecimal price = room.getPrice() != null ? room.getPrice() : BigDecimal.ZERO;
        if (prefs.getMaxBudget() != null && price.compareTo(prefs.getMaxBudget()) > 0) {
            return null;
        }
        if (prefs.getMinBudget() != null && price.compareTo(prefs.getMinBudget()) < 0) {
            return null;
        }

        int score = 40;
        List<String> reasons = new ArrayList<>();

        if (prefs.getLocation() != null) {
            score += 20;
            reasons.add("Located in " + prop.getLocation());
        }
        if (prefs.getMaxBudget() != null) {
            score += 15;
            reasons.add("Within your budget at " + price + "/night");
        } else {
            reasons.add("Listed at " + price + "/night");
        }
        if (prefs.getGuests() != null && room.getCapacity() != null) {
            score += 10;
            reasons.add("Fits " + prefs.getGuests() + " guest(s) (capacity " + room.getCapacity() + ")");
        }

        List<String> detectedAmenities = extractKnownAmenities(combinedText);
        List<String> matchedAmenities = new ArrayList<>();
        if (prefs.getAmenities() != null && !prefs.getAmenities().isEmpty()) {
            for (String reqAmenity : prefs.getAmenities()) {
                String normalized = reqAmenity.toLowerCase(Locale.ROOT);
                if (combinedText.contains(normalized) || detectedAmenities.contains(normalized)) {
                    matchedAmenities.add(reqAmenity);
                    score += 8;
                }
            }
            if (!matchedAmenities.isEmpty()) {
                reasons.add("Matches requested features: " + String.join(", ", matchedAmenities));
            }
        } else if (!detectedAmenities.isEmpty()) {
            matchedAmenities.addAll(detectedAmenities.stream().limit(4).toList());
        }

        if (prefs.getPreferenceType() != null && combinedText.contains(prefs.getPreferenceType().toLowerCase(Locale.ROOT))) {
            score += 10;
            reasons.add("Matches " + prefs.getPreferenceType() + " stay preference");
        }

        boolean dateVerified = !hasDates || availabilityResult.verified();
        boolean availableForDates = !hasDates || !availabilityResult.verified()
                || Boolean.TRUE.equals(availabilityResult.roomAvailability().get(room.getRoomId()));
        if (hasDates && availabilityResult.verified() && availableForDates) {
            score += 10;
            reasons.add("Available for " + prefs.getCheckInDate() + " to " + prefs.getCheckOutDate());
        }

        RecommendationItem item = new RecommendationItem();
        item.setPropertyId(prop.getPropertyId());
        item.setPropertyName(prop.getName());
        item.setLocation(prop.getLocation());
        item.setPropertyDescription(prop.getDescription());
        item.setRoomId(room.getRoomId());
        item.setRoomNumber(room.getRoomNumber());
        item.setRoomType(room.getRoomType());
        item.setPricePerNight(price);
        item.setNights(nights);
        item.setEstimatedTotalPrice(price.multiply(BigDecimal.valueOf(nights)));
        item.setCapacity(room.getCapacity());
        item.setAvailabilityStatus(room.getAvailabilityStatus());
        item.setAvailableForDates(availableForDates);
        item.setAvailabilityVerified(dateVerified);
        item.setMatchScore(Math.min(100, score));
        item.setMatchedAmenities(matchedAmenities);
        item.setMatchReasons(reasons);
        item.setWhyRecommended(String.join(" • ", reasons));
        return item;
    }

    private List<PropertyComparisonItem> buildComparisonsFromPreferences(
            List<PropertyDTO> allProperties,
            List<RoomDTO> allRooms,
            ExtractedPreferences prefs,
            BackendCatalogClient.AvailabilityResult availabilityResult,
            boolean hasDates) {

        List<PropertyDTO> targets = new ArrayList<>();
        if (prefs.getRequestedPropertyNames() != null && !prefs.getRequestedPropertyNames().isEmpty()) {
            for (String name : prefs.getRequestedPropertyNames()) {
                allProperties.stream()
                        .filter(p -> p.getName() != null && p.getName().equalsIgnoreCase(name))
                        .findFirst()
                        .ifPresent(targets::add);
            }
        }
        if (targets.size() < 2) {
            for (PropertyDTO p : allProperties) {
                if (prefs.getLocation() == null || (p.getLocation() != null
                        && p.getLocation().toLowerCase(Locale.ROOT).contains(prefs.getLocation().toLowerCase(Locale.ROOT)))) {
                    if (targets.stream().noneMatch(t -> Objects.equals(t.getPropertyId(), p.getPropertyId()))) {
                        targets.add(p);
                    }
                }
                if (targets.size() >= 3) {
                    break;
                }
            }
        }
        if (targets.size() < 2) {
            return List.of();
        }
        return buildComparisonItems(targets.stream().limit(3).toList(), allRooms, prefs.getGuests(), availabilityResult, hasDates);
    }

    private List<PropertyComparisonItem> buildComparisonItems(
            List<PropertyDTO> properties,
            List<RoomDTO> allRooms,
            Integer guests,
            BackendCatalogClient.AvailabilityResult availabilityResult,
            boolean hasDates) {

        List<PropertyComparisonItem> items = new ArrayList<>();
        for (PropertyDTO prop : properties) {
            List<RoomDTO> propRooms = allRooms.stream()
                    .filter(r -> Objects.equals(r.getPropertyId(), prop.getPropertyId()))
                    .filter(r -> "AVAILABLE".equalsIgnoreCase(r.getAvailabilityStatus()))
                    .filter(r -> !hasDates || !availabilityResult.verified()
                            || Boolean.TRUE.equals(availabilityResult.roomAvailability().get(r.getRoomId())))
                    .toList();

            BigDecimal minPrice = propRooms.stream()
                    .map(RoomDTO::getPrice)
                    .filter(Objects::nonNull)
                    .min(Comparator.naturalOrder())
                    .orElse(null);
            BigDecimal maxPrice = propRooms.stream()
                    .map(RoomDTO::getPrice)
                    .filter(Objects::nonNull)
                    .max(Comparator.naturalOrder())
                    .orElse(null);
            int maxCap = propRooms.stream()
                    .map(RoomDTO::getCapacity)
                    .filter(Objects::nonNull)
                    .max(Integer::compareTo)
                    .orElse(0);
            List<String> roomTypes = propRooms.stream()
                    .map(RoomDTO::getRoomType)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();

            String text = ((prop.getDescription() != null ? prop.getDescription() : "") + " "
                    + String.join(" ", roomTypes)).toLowerCase(Locale.ROOT);
            List<String> amenities = extractKnownAmenities(text);

            List<String> pros = new ArrayList<>();
            List<String> cons = new ArrayList<>();
            if (minPrice != null) {
                pros.add("Rooms starting from " + minPrice + "/night");
            }
            if (!propRooms.isEmpty()) {
                pros.add(propRooms.size() + " available room option(s)");
            } else {
                cons.add("No currently available rooms for the selected criteria");
            }
            if (!amenities.isEmpty()) {
                pros.add("Highlights: " + String.join(", ", amenities.stream().limit(4).toList()));
            }
            if (guests != null && maxCap < guests) {
                cons.add("Max single-room capacity (" + maxCap + ") is below " + guests + " guests");
            }

            Long bestRoomId = propRooms.stream()
                    .filter(r -> guests == null || (r.getCapacity() != null && r.getCapacity() >= guests))
                    .min(Comparator.comparing(RoomDTO::getPrice, Comparator.nullsLast(Comparator.naturalOrder())))
                    .map(RoomDTO::getRoomId)
                    .orElse(null);

            PropertyComparisonItem comp = new PropertyComparisonItem();
            comp.setPropertyId(prop.getPropertyId());
            comp.setPropertyName(prop.getName());
            comp.setLocation(prop.getLocation());
            comp.setDescription(prop.getDescription());
            comp.setContact(prop.getContact());
            comp.setMinPricePerNight(minPrice);
            comp.setMaxPricePerNight(maxPrice);
            comp.setAvailableRoomCount(propRooms.size());
            comp.setMaxRoomCapacity(maxCap);
            comp.setRoomTypes(roomTypes);
            comp.setDetectedAmenities(amenities);
            comp.setPros(pros);
            comp.setCons(cons);
            comp.setBestMatchingRoomId(bestRoomId);
            items.add(comp);
        }
        return items;
    }

    private List<String> extractKnownAmenities(String lowercaseText) {
        List<String> found = new ArrayList<>();
        for (String tag : KNOWN_AMENITY_TAGS) {
            if (lowercaseText.contains(tag)) {
                found.add(tag);
            }
        }
        return found;
    }

    private String buildReply(
            String message,
            ExtractedPreferences prefs,
            List<RecommendationItem> recommendations,
            List<PropertyComparisonItem> comparisons,
            boolean availabilityVerified) {

        if (recommendations.isEmpty() && comparisons.isEmpty()) {
            return "I couldn't find an available GrandStay room matching all of your current filters. "
                    + "Try widening your budget, changing the location, or adjusting your dates.";
        }
        StringBuilder sb = new StringBuilder();
        if (!recommendations.isEmpty()) {
            RecommendationItem top = recommendations.get(0);
            sb.append(String.format("I found %d matching GrandStay option(s). Top pick: %s in %s (%s #%s at %s/night).",
                    recommendations.size(), top.getPropertyName(), top.getLocation(),
                    top.getRoomType(), top.getRoomNumber(), top.getPricePerNight()));
        }
        if (!comparisons.isEmpty()) {
            sb.append(" I have also prepared a side-by-side comparison of ")
                    .append(comparisons.size())
                    .append(" properties.");
        }
        if (!availabilityVerified && prefs.getCheckInDate() != null) {
            sb.append(" Note: live date availability could not be verified with booking-service right now.");
        }
        return sb.toString().trim();
    }

    private void mergePreferences(ExtractedPreferences target, ExtractedPreferences ai) {
        if (target.getLocation() == null && ai.getLocation() != null) {
            target.setLocation(ai.getLocation());
        }
        if (target.getMinBudget() == null && ai.getMinBudget() != null) {
            target.setMinBudget(ai.getMinBudget());
        }
        if (target.getMaxBudget() == null && ai.getMaxBudget() != null) {
            target.setMaxBudget(ai.getMaxBudget());
        }
        if (target.getCheckInDate() == null && ai.getCheckInDate() != null) {
            target.setCheckInDate(ai.getCheckInDate());
        }
        if (target.getCheckOutDate() == null && ai.getCheckOutDate() != null) {
            target.setCheckOutDate(ai.getCheckOutDate());
        }
        if (target.getGuests() == null && ai.getGuests() != null) {
            target.setGuests(ai.getGuests());
        }
        if (target.getPreferenceType() == null && ai.getPreferenceType() != null) {
            target.setPreferenceType(ai.getPreferenceType());
        }
        if (ai.getAmenities() != null && !ai.getAmenities().isEmpty()) {
            Set<String> merged = new LinkedHashSet<>(target.getAmenities());
            merged.addAll(ai.getAmenities());
            target.setAmenities(new ArrayList<>(merged));
        }
        if (ai.isComparisonRequested()) {
            target.setComparisonRequested(true);
            target.setIntent("COMPARE");
        }
    }

    private void validateRequestConstraints(
            LocalDate checkIn,
            LocalDate checkOut,
            BigDecimal minBudget,
            BigDecimal maxBudget,
            Integer guests) {
        if ((checkIn != null && checkOut == null) || (checkIn == null && checkOut != null)) {
            throw new IllegalArgumentException("Both checkInDate and checkOutDate must be provided together.");
        }
        if (checkIn != null && !checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("checkOutDate must be after checkInDate.");
        }
        if (minBudget != null && minBudget.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("minBudget cannot be negative.");
        }
        if (maxBudget != null && maxBudget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("maxBudget must be greater than zero.");
        }
        if (minBudget != null && maxBudget != null && minBudget.compareTo(maxBudget) > 0) {
            throw new IllegalArgumentException("minBudget cannot exceed maxBudget.");
        }
        if (guests != null && guests <= 0) {
            throw new IllegalArgumentException("guests must be at least 1.");
        }
    }
}
