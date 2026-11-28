package com.hospitality.room.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.room.dto.RoomRequest;
import com.hospitality.room.dto.RoomResponse;
import com.hospitality.room.exception.GlobalExceptionHandler;
import com.hospitality.room.security.JwtAuthenticationFilter;
import com.hospitality.room.security.SecurityConfig;
import com.hospitality.room.service.RoomService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RoomController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class RoomControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RoomService roomService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() throws Exception {
        doAnswer(invocation -> {
            ServletRequest req = invocation.getArgument(0);
            ServletResponse res = invocation.getArgument(1);
            FilterChain chain = invocation.getArgument(2);
            chain.doFilter(req, res);
            return null;
        }).when(jwtAuthenticationFilter).doFilter(any(), any(), any());
    }

    @Test
    @DisplayName("GET /api/rooms is public and returns 200 OK")
    void testGetAllRooms_Public() throws Exception {
        RoomResponse response = new RoomResponse(1L, 10L, "101", "Deluxe", 120.0, 2, "AVAILABLE");
        when(roomService.getAllRooms()).thenReturn(List.of(response));

        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roomNumber").value("101"))
                .andExpect(jsonPath("$[0].price").value(120.0));
    }

    @Test
    @DisplayName("GET /api/rooms/{id} is public and returns 200 OK")
    void testGetRoomById_Public() throws Exception {
        RoomResponse response = new RoomResponse(1L, 10L, "101", "Deluxe", 120.0, 2, "AVAILABLE");
        when(roomService.getRoomById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/rooms/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(1))
                .andExpect(jsonPath("$.roomNumber").value("101"));
    }

    @Test
    @DisplayName("GET /api/rooms/property/{propertyId} is public and returns 200 OK")
    void testGetRoomsByPropertyId_Public() throws Exception {
        RoomResponse response = new RoomResponse(1L, 10L, "101", "Deluxe", 120.0, 2, "AVAILABLE");
        when(roomService.getRoomsByPropertyId(10L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/rooms/property/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].propertyId").value(10));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/rooms is forbidden (403) for ROLE_USER")
    void testCreateRoom_UserForbidden() throws Exception {
        RoomRequest request = new RoomRequest(10L, "101", "Deluxe", 120.0, 2, "AVAILABLE");

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /api/rooms succeeds (201) for ROLE_ADMIN")
    void testCreateRoom_AdminSuccess() throws Exception {
        RoomRequest request = new RoomRequest(10L, "101", "Deluxe", 120.0, 2, "AVAILABLE");
        RoomResponse response = new RoomResponse(1L, 10L, "101", "Deluxe", 120.0, 2, "AVAILABLE");
        when(roomService.createRoom(any(RoomRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomId").value(1))
                .andExpect(jsonPath("$.roomNumber").value("101"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("DELETE /api/rooms/{id} succeeds (204) for ROLE_ADMIN")
    void testDeleteRoom_AdminSuccess() throws Exception {
        mockMvc.perform(delete("/api/rooms/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PUT /api/rooms/{id}/availability is permitted and returns 200 OK")
    void testUpdateAvailability_Permitted() throws Exception {
        RoomResponse response = new RoomResponse(1L, 10L, "101", "Deluxe", 120.0, 2, "BOOKED");
        when(roomService.updateAvailability(eq(1L), eq("BOOKED"))).thenReturn(response);

        mockMvc.perform(put("/api/rooms/1/availability").param("status", "BOOKED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availabilityStatus").value("BOOKED"));
    }
}
