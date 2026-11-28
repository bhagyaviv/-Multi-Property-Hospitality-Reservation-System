package com.hospitality.property.security;

import com.hospitality.property.controller.PropertyController;
import com.hospitality.property.dto.PropertyResponse;
import com.hospitality.property.service.PropertyService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PropertyController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtils.class})
@TestPropertySource(properties = {
        "jwt.secret=HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345"
})
class PropertyJwtSecurityTest {

    private static final String SECRET = "HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtils jwtUtils;

    @MockBean
    private PropertyService propertyService;

    private String token(String role, long offsetMs) {
        return Jwts.builder()
                .setSubject("user@grandstay.com")
                .claim("userId", 1L)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + offsetMs))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void validatesJwtAndEnforcesAdminRoleOnPropertyCreation() throws Exception {
        String validAdmin = token("ADMIN", 3600_000L);
        String validUser = token("USER", 3600_000L);
        String expired = token("ADMIN", -3600_000L);

        assertThat(jwtUtils.validateToken(validAdmin)).isTrue();
        assertThat(jwtUtils.extractEmail(validAdmin)).isEqualTo("user@grandstay.com");
        assertThat(jwtUtils.extractRole(validAdmin)).isEqualTo("ADMIN");
        assertThat(jwtUtils.validateToken(expired)).isFalse();
        assertThat(jwtUtils.validateToken(validAdmin + "bad")).isFalse();

        String payload = "{\"name\":\"GrandStay Goa\",\"location\":\"Goa\",\"description\":\"Resort\",\"contact\":\"goa@grandstay.com\"}";

        mockMvc.perform(post("/api/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/properties")
                        .header("Authorization", "Bearer " + validUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        when(propertyService.createProperty(any())).thenReturn(new PropertyResponse(1L, "GrandStay Goa", "Goa", "Resort", "goa@grandstay.com"));

        mockMvc.perform(post("/api/properties")
                        .header("Authorization", "Bearer " + validAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());
    }
}
