package com.hospitality.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.user.dto.ForgotPasswordRequest;
import com.hospitality.user.dto.ResetPasswordRequest;
import com.hospitality.user.entity.User;
import com.hospitality.user.exception.RateLimitExceededException;
import com.hospitality.user.repository.UserRepository;
import com.hospitality.user.security.JwtAuthenticationFilter;
import com.hospitality.user.security.JwtUtils;
import com.hospitality.user.security.SecurityConfig;
import com.hospitality.user.service.PasswordResetService;
import com.hospitality.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, UserController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtils.class})
@TestPropertySource(properties = {
        "jwt.secret=HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345",
        "jwt.expiration=86400000"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtils jwtUtils;

    @MockBean
    private PasswordResetService passwordResetService;

    @MockBean
    private UserService userService;

    @MockBean
    private UserRepository userRepository;

    @Test
    void forgotPasswordAndResetPasswordEndpointsWorkWithoutJwt() throws Exception {
        when(passwordResetService.requestPasswordReset(any(ForgotPasswordRequest.class), anyString()))
                .thenReturn(PasswordResetService.GENERIC_FORGOT_PASSWORD_MESSAGE);
        doNothing().when(passwordResetService).resetPassword(any(ResetPasswordRequest.class));

        ForgotPasswordRequest forgotReq = new ForgotPasswordRequest();
        forgotReq.setEmail("alice@example.com");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.GENERIC_FORGOT_PASSWORD_MESSAGE));

        ResetPasswordRequest resetReq = new ResetPasswordRequest();
        resetReq.setToken("valid-token");
        resetReq.setNewPassword("NewStrong@2026");
        resetReq.setConfirmPassword("NewStrong@2026");

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void returns429WhenForgotPasswordRateLimited() throws Exception {
        when(passwordResetService.requestPasswordReset(any(ForgotPasswordRequest.class), anyString()))
                .thenThrow(new RateLimitExceededException("Too many password reset requests"));

        ForgotPasswordRequest forgotReq = new ForgotPasswordRequest();
        forgotReq.setEmail("alice@example.com");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotReq)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void rejectsJwtIssuedBeforePasswordUpdatedAt() throws Exception {
        String oldToken = jwtUtils.generateToken(10L, "alice@example.com", "USER", "Alice");
        User user = new User(10L, "Alice", "alice@example.com", "hash", "USER", LocalDateTime.now().minusDays(1));
        user.setPasswordUpdatedAt(LocalDateTime.now().plusSeconds(5));
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/users/10")
                        .header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isUnauthorized());
    }
}
