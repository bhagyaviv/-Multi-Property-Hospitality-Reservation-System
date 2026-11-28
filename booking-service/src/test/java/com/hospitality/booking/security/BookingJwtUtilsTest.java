package com.hospitality.booking.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class BookingJwtUtilsTest {

    private static final String SECRET = "HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345";

    @Test
    void extractsClaimsAndRejectsExpiredOrTamperedTokens() {
        JwtUtils jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", SECRET);

        String valid = Jwts.builder()
                .setSubject("guest@grandstay.com")
                .claim("userId", 42L)
                .claim("role", "USER")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600_000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();

        String expired = Jwts.builder()
                .setSubject("guest@grandstay.com")
                .claim("userId", 42L)
                .claim("role", "USER")
                .setIssuedAt(new Date(System.currentTimeMillis() - 7200_000L))
                .setExpiration(new Date(System.currentTimeMillis() - 3600_000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();

        assertThat(jwtUtils.validateToken(valid)).isTrue();
        assertThat(jwtUtils.extractEmail(valid)).isEqualTo("guest@grandstay.com");
        assertThat(jwtUtils.extractRole(valid)).isEqualTo("USER");
        assertThat(jwtUtils.extractUserId(valid)).isEqualTo(42L);
        assertThat(jwtUtils.validateToken(expired)).isFalse();
        assertThat(jwtUtils.validateToken(valid + "tampered")).isFalse();
    }
}
