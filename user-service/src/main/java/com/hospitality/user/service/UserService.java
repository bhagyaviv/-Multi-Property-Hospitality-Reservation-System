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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
    }

    public UserDTO register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail().trim().toLowerCase())) {
            throw new UserAlreadyExistsException("User with email " + request.getEmail() + " already exists");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(request.getEmail().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        String role = request.getRole();
        if (role == null || role.isBlank()) {
            role = "USER";
        } else {
            role = role.trim().toUpperCase();
            if (!role.equals("ADMIN") && !role.equals("USER")) {
                role = "USER";
            }
        }
        user.setRole(role);

        User saved = userRepository.save(user);
        return new UserDTO(saved.getUserId(), saved.getName(), saved.getEmail(), saved.getRole(), saved.getCreatedAt());
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail().trim().toLowerCase())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtUtils.generateToken(user.getUserId(), user.getEmail(), user.getRole(), user.getName());
        return new AuthResponse(token, user.getUserId(), user.getName(), user.getEmail(), user.getRole());
    }

    public UserDTO getUserById(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return new UserDTO(user.getUserId(), user.getName(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
