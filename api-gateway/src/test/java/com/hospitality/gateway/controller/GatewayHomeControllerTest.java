package com.hospitality.gateway.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

class GatewayHomeControllerTest {

    private final GatewayHomeController controller = new GatewayHomeController();

    @Test
    @DisplayName("home() returns HTML containing API Gateway branding and service routes")
    void testHomeEndpointContent() {
        Mono<String> monoResult = controller.home();
        assertNotNull(monoResult);

        String html = monoResult.block();
        assertNotNull(html);
        assertTrue(html.contains("GrandStay - API Gateway (:8090)"), "Must include gateway title");
        assertTrue(html.contains("Configured Gateway Proxy Routes"), "Must include configured routes header");
        assertTrue(html.contains("/api/users/**"), "Must list user service route");
        assertTrue(html.contains("/api/properties"), "Must list property service route");
        assertTrue(html.contains("/api/rooms"), "Must list room service route");
        assertTrue(html.contains("/api/bookings/**"), "Must list booking service route");
        assertTrue(html.contains("/api/notifications/**"), "Must list notification service route");
        assertTrue(html.contains("/api/ai/**"), "Must list AI recommendation service route");
        assertTrue(html.contains("Online (:8090)"), "Must indicate online status");
    }
}
