package com.hospitality.ai.security;

import java.security.Principal;

public record UserPrincipal(Long userId, String email, String role) implements Principal {
    @Override
    public String getName() {
        return email;
    }
}
