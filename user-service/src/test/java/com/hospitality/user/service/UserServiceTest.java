package com.hospitality.user.service;

import com.hospitality.user.dto.AuthResponse;
import com.hospitality.user.dto.LoginRequest;
import com.hospitality.user.dto.RegisterRequest;
import com.hospitality.user.dto.UserDTO;
import com.hospitality.user.entity.User;
import com.hospitality.user.exception.InvalidCredentialsException;
import com.hospitality.user.exception.ResourceNotFoundException;
import com.hospitality.user.exception.UserAlreadyExistsException;
import com.hospitality.user.repository.UserRepository;
import com.hospitality.user.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtils jwtUtils;

    @InjectMocks
    private UserService userService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User();
        sampleUser.setUserId(1L);
        sampleUser.setName("Alice Guest");
        sampleUser.setEmail("alice@hospitality.com");
        sampleUser.setPassword("$2a$10$hashedPasswordHere");
        sampleUser.setRole("USER");
        sampleUser.setCreatedAt(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should register new user and hash password with BCrypt")
    void testRegister_Success() {
        RegisterRequest request = new RegisterRequest();
        request.setName("Alice Guest");
        request.setEmail("alice@hospitality.com");
        request.setPassword("plainPass123");
        request.setRole("USER");

        when(userRepository.existsByEmail("alice@hospitality.com")).thenReturn(false);
        when(passwordEncoder.encode("plainPass123")).thenReturn("$2a$10$hashedPasswordHere");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        UserDTO response = userService.register(request);

        assertNotNull(response);
        assertEquals(1L, response.getUserId());
        assertEquals("Alice Guest", response.getName());
        assertEquals("alice@hospitality.com", response.getEmail());
        assertEquals("USER", response.getRole());
        verify(passwordEncoder, times(1)).encode("plainPass123");
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw UserAlreadyExistsException when registering existing email")
    void testRegister_DuplicateEmail_ThrowsException() {
        RegisterRequest request = new RegisterRequest();
        request.setName("Alice Guest");
        request.setEmail("alice@hospitality.com");
        request.setPassword("plainPass123");

        when(userRepository.existsByEmail("alice@hospitality.com")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> userService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should default role to USER when blank or invalid")
    void testRegister_DefaultRoleWhenInvalid() {
        RegisterRequest request = new RegisterRequest();
        request.setName("Bob Guest");
        request.setEmail("bob@hospitality.com");
        request.setPassword("pass123");
        request.setRole("SUPERUSER");

        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setUserId(2L);
            return u;
        });

        UserDTO response = userService.register(request);
        assertEquals("USER", response.getRole());
    }

    @Test
    @DisplayName("Should authenticate user and return JWT token")
    void testLogin_Success() {
        LoginRequest request = new LoginRequest();
        request.setEmail("alice@hospitality.com");
        request.setPassword("plainPass123");

        when(userRepository.findByEmail("alice@hospitality.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("plainPass123", sampleUser.getPassword())).thenReturn(true);
        when(jwtUtils.generateToken(1L, "alice@hospitality.com", "USER", "Alice Guest")).thenReturn("jwt.token.string");

        AuthResponse authResponse = userService.login(request);

        assertNotNull(authResponse);
        assertEquals("jwt.token.string", authResponse.getToken());
        assertEquals(1L, authResponse.getUserId());
        assertEquals("alice@hospitality.com", authResponse.getEmail());
        assertEquals("USER", authResponse.getRole());
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException on wrong password")
    void testLogin_WrongPassword_ThrowsException() {
        LoginRequest request = new LoginRequest();
        request.setEmail("alice@hospitality.com");
        request.setPassword("wrongPassword");

        when(userRepository.findByEmail("alice@hospitality.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("wrongPassword", sampleUser.getPassword())).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> userService.login(request));
        verify(jwtUtils, never()).generateToken(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException when account does not exist")
    void testLogin_UnknownAccount_ThrowsException() {
        LoginRequest request = new LoginRequest();
        request.setEmail("unknown@hospitality.com");
        request.setPassword("pass123");

        when(userRepository.findByEmail("unknown@hospitality.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class, () -> userService.login(request));
    }

    @Test
    @DisplayName("Should retrieve user by ID")
    void testGetUserById_Success() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));

        UserDTO dto = userService.getUserById(1L);

        assertNotNull(dto);
        assertEquals(1L, dto.getUserId());
        assertEquals("alice@hospitality.com", dto.getEmail());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user ID not found")
    void testGetUserById_NotFound_ThrowsException() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(999L));
    }
}
