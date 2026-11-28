package com.hospitality.property.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.property.dto.PropertyRequest;
import com.hospitality.property.dto.PropertyResponse;
import com.hospitality.property.exception.GlobalExceptionHandler;
import com.hospitality.property.security.JwtAuthenticationFilter;
import com.hospitality.property.security.JwtUtils;
import com.hospitality.property.security.SecurityConfig;
import com.hospitality.property.service.PropertyService;
import jakarta.servlet.FilterChain;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PropertyController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class PropertyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private PropertyService propertyService;

    @MockBean
    private JwtUtils jwtUtils;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() throws Exception {
        doAnswer(invocation -> {
            jakarta.servlet.FilterChain chain = invocation.getArgument(2);
            chain.doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(jwtAuthenticationFilter).doFilter(any(), any(), any());
    }

    @Test
    @DisplayName("GET /api/properties is public and returns 200 OK without token")
    void testGetAllProperties_Public_Returns200() throws Exception {
        PropertyResponse p = new PropertyResponse(1L, "Azure Bay Resort", "San Diego", "Bay view resort", "+1-619-555-0123");
        when(propertyService.getAllProperties(null)).thenReturn(List.of(p));

        mockMvc.perform(get("/api/properties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Azure Bay Resort"));
    }

    @Test
    @DisplayName("GET /api/properties/{id} is public and returns 200 OK")
    void testGetPropertyById_Public_Returns200() throws Exception {
        PropertyResponse p = new PropertyResponse(1L, "Azure Bay Resort", "San Diego", "Bay view resort", "+1-619-555-0123");
        when(propertyService.getPropertyById(1L)).thenReturn(p);

        mockMvc.perform(get("/api/properties/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Azure Bay Resort"));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/properties with USER role should return 403 Forbidden")
    void testCreateProperty_UserRole_Forbidden() throws Exception {
        PropertyRequest request = new PropertyRequest();
        request.setName("New Property");
        request.setLocation("Chicago");
        request.setDescription("City hotel");
        request.setContact("+1-312-555-0144");

        mockMvc.perform(post("/api/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /api/properties with ADMIN role should return 201 Created")
    void testCreateProperty_AdminRole_Created() throws Exception {
        PropertyRequest request = new PropertyRequest();
        request.setName("New Property");
        request.setLocation("Chicago");
        request.setDescription("City hotel");
        request.setContact("+1-312-555-0144");

        PropertyResponse response = new PropertyResponse(2L, "New Property", "Chicago", "City hotel", "+1-312-555-0144");
        when(propertyService.createProperty(any(PropertyRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.propertyId").value(2))
                .andExpect(jsonPath("$.name").value("New Property"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("DELETE /api/properties/{id} with ADMIN role should return 204 No Content")
    void testDeleteProperty_AdminRole_Success() throws Exception {
        mockMvc.perform(delete("/api/properties/1"))
                .andExpect(status().isNoContent());
    }
}
