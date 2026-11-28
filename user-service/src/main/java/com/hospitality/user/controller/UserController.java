package com.hospitality.user.controller;

import com.hospitality.user.dto.AuthResponse;
import com.hospitality.user.dto.LoginRequest;
import com.hospitality.user.dto.RegisterRequest;
import com.hospitality.user.dto.UserDTO;
import com.hospitality.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.hospitality.user.security.SecurityUtils;
import com.hospitality.user.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserDTO> register(@Valid @RequestBody RegisterRequest request) {
        UserDTO userDTO = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(userDTO);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = userService.login(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(@PathVariable("id") Long id) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !id.equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to view another user's profile");
        }
        UserDTO userDTO = userService.getUserById(id);
        return ResponseEntity.ok(userDTO);
    }
}
