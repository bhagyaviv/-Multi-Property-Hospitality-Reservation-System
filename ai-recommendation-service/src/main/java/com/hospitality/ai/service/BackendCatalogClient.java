package com.hospitality.ai.service;

import com.hospitality.ai.dto.AvailabilityBatchRequest;
import com.hospitality.ai.dto.PropertyDTO;
import com.hospitality.ai.dto.RoomDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.*;

@Service
public class BackendCatalogClient {

    private static final Logger log = LoggerFactory.getLogger(BackendCatalogClient.class);

    private final RestTemplate loadBalancedRestTemplate;

    public BackendCatalogClient(@Qualifier("loadBalancedRestTemplate") RestTemplate loadBalancedRestTemplate) {
        this.loadBalancedRestTemplate = loadBalancedRestTemplate;
    }

    public List<PropertyDTO> fetchAllProperties() {
        try {
            ResponseEntity<List<PropertyDTO>> response = loadBalancedRestTemplate.exchange(
                    "http://property-service/api/properties",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<>() {}
            );
            return response.getBody() != null ? response.getBody() : List.of();
        } catch (Exception ex) {
            log.warn("Failed to fetch properties from property-service: {}", ex.getMessage());
            return List.of();
        }
    }

    public List<RoomDTO> fetchAllRooms() {
        try {
            ResponseEntity<List<RoomDTO>> response = loadBalancedRestTemplate.exchange(
                    "http://room-service/api/rooms",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<>() {}
            );
            return response.getBody() != null ? response.getBody() : List.of();
        } catch (Exception ex) {
            log.warn("Failed to fetch rooms from room-service: {}", ex.getMessage());
            return List.of();
        }
    }

    public AvailabilityResult checkBatchAvailability(List<Long> roomIds, LocalDate checkIn, LocalDate checkOut) {
        if (roomIds == null || roomIds.isEmpty() || checkIn == null || checkOut == null) {
            return new AvailabilityResult(false, Map.of());
        }
        try {
            AvailabilityBatchRequest request = new AvailabilityBatchRequest(roomIds, checkIn, checkOut);
            ResponseEntity<Map<Long, Boolean>> response = loadBalancedRestTemplate.exchange(
                    "http://booking-service/api/bookings/availability/batch",
                    HttpMethod.POST,
                    new HttpEntity<>(request),
                    new ParameterizedTypeReference<>() {}
            );
            Map<Long, Boolean> body = response.getBody();
            if (body == null) {
                return new AvailabilityResult(false, Map.of());
            }
            return new AvailabilityResult(true, body);
        } catch (Exception ex) {
            log.warn("Failed to verify live availability from booking-service: {}", ex.getMessage());
            return new AvailabilityResult(false, Map.of());
        }
    }

    public record AvailabilityResult(boolean verified, Map<Long, Boolean> roomAvailability) {
    }
}
