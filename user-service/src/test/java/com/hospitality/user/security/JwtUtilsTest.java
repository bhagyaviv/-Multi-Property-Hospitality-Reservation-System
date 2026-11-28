package com.hospitality.user.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilsTest {

    private JwtUtils jwtUtils;
    private final String secret = "HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345";
    private final long expirationMs = 3600000; // 1 hour

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", secret);
        ReflectionTestUtils.setField(jwtUtils, "jwtExpirationMs", expirationMs);
    }

    @Test
    @DisplayName("Should generate valid token with correct claims")
    void testGenerateAndValidateToken_Success() {
        String token = jwtUtils.generateToken(1L, "guest@hospitality.com", "USER", "Guest User");
        assertNotNull(token);
        assertTrue(jwtUtils.validateToken(token));

        assertEquals("guest@hospitality.com", jwtUtils.extractEmail(token));
        assertEquals("USER", jwtUtils.extractRole(token));
        assertEquals(1L, jwtUtils.extractUserId(token));
    }

    @Test
    @DisplayName("Should correctly extract all custom claims")
    void testExtractClaims() {
        String token = jwtUtils.generateToken(42L, "admin@hospitality.com", "ADMIN", "Administrator");
        Claims claims = jwtUtils.extractClaims(token);

        assertEquals("admin@hospitality.com", claims.getSubject());
        assertEquals("ADMIN", claims.get("role"));
        assertEquals("Administrator", claims.get("name"));
        assertEquals(42L, ((Number) claims.get("userId")).longValue());
    }

    @Test
    @DisplayName("Should reject expired token")
    void testExpiredToken_ReturnsFalse() {
        // Set expiration to negative value (already expired)
        ReflectionTestUtils.setField(jwtUtils, "jwtExpirationMs", -1000L);
        String expiredToken = jwtUtils.generateToken(1L, "guest@hospitality.com", "USER", "Guest");

        assertFalse(jwtUtils.validateToken(expiredToken));
    }

    @Test
    @DisplayName("Should reject tampered token")
    void testTamperedToken_ReturnsFalse() {
        String token = jwtUtils.generateToken(1L, "guest@hospitality.com", "USER", "Guest");
        String tamperedToken = token + "tampered";

        assertFalse(jwtUtils.validateToken(tamperedToken));
    }

    @Test
    @DisplayName("Should reject malformed token string")
    void testMalformedToken_ReturnsFalse() {
        assertFalse(jwtUtils.validateToken("not.a.valid.jwt.token"));
        assertFalse(jwtUtils.validateToken(""));
        assertFalse(jwtUtils.validateToken(null));
    }
}
