package com.hospitality.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.user.dto.AuthResponse;
import com.hospitality.user.dto.LoginRequest;
import com.hospitality.user.dto.RegisterRequest;
import com.hospitality.user.dto.UserDTO;
import com.hospitality.user.exception.GlobalExceptionHandler;
import com.hospitality.user.exception.InvalidCredentialsException;
import com.hospitality.user.security.JwtAuthenticationFilter;
import com.hospitality.user.security.JwtUtils;
import com.hospitality.user.security.SecurityConfig;
import com.hospitality.user.security.UserPrincipal;
import com.hospitality.user.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtUtils jwtUtils;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @org.junit.jupiter.api.BeforeEach
    void setUp() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            jakarta.servlet.FilterChain chain = invocation.getArgument(2);
            chain.doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(jwtAuthenticationFilter).doFilter(any(), any(), any());
    }

    @Test
    @DisplayName("POST /api/users/register should return 201 Created")
    void testRegister_Success() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setName("John Doe");
        request.setEmail("john@example.com");
        request.setPassword("password123");
        request.setRole("USER");

        UserDTO responseDTO = new UserDTO(10L, "John Doe", "john@example.com", "USER", LocalDateTime.now());
        when(userService.register(any(RegisterRequest.class))).thenReturn(responseDTO);

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(10))
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/users/register should return 400 Bad Request on blank email")
    void testRegister_ValidationFailure() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setName("John Doe");
        request.setEmail(""); // invalid
        request.setPassword("pass");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /api/users/login should return 200 OK with AuthResponse")
    void testLogin_Success() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("john@example.com");
        request.setPassword("password123");

        AuthResponse authResponse = new AuthResponse("mock.jwt.token", 10L, "John Doe", "john@example.com", "USER");
        when(userService.login(any(LoginRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mock.jwt.token"))
                .andExpect(jsonPath("$.userId").value(10))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    @DisplayName("POST /api/users/login should return 401 Unauthorized on invalid credentials")
    void testLogin_InvalidCredentials() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("john@example.com");
        request.setPassword("wrong");

        when(userService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    @DisplayName("GET /api/users/{id} by same authenticated user should return 200 OK")
    void testGetUserById_OwnProfile_Success() throws Exception {
        UserPrincipal principal = new UserPrincipal(10L, "john@example.com", "USER");
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));

        UserDTO responseDTO = new UserDTO(10L, "John Doe", "john@example.com", "USER", LocalDateTime.now());
        when(userService.getUserById(10L)).thenReturn(responseDTO);

        mockMvc.perform(get("/api/users/10")
                        .with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(10))
                .andExpect(jsonPath("$.email").value("john@example.com"));
    }

    @Test
    @DisplayName("GET /api/users/{id} by different USER should return 403 Forbidden")
    void testGetUserById_DifferentUser_Forbidden() throws Exception {
        UserPrincipal principal = new UserPrincipal(10L, "john@example.com", "USER");
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));

        // User 10 attempts to fetch User 99's profile
        mockMvc.perform(get("/api/users/99")
                        .with(authentication(auth)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("You are not authorized to view another user's profile"));
    }

    @Test
    @DisplayName("GET /api/users/{id} by ADMIN should allow viewing other profiles with 200 OK")
    void testGetUserById_Admin_Allowed() throws Exception {
        UserPrincipal adminPrincipal = new UserPrincipal(1L, "admin@example.com", "ADMIN");
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(adminPrincipal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN")));

        UserDTO responseDTO = new UserDTO(99L, "Target User", "target@example.com", "USER", LocalDateTime.now());
        when(userService.getUserById(99L)).thenReturn(responseDTO);

        mockMvc.perform(get("/api/users/99")
                        .with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(99));
    }
}
