package com.hospitality.user.security;

import com.hospitality.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtUtils jwtUtils, ObjectProvider<UserRepository> userRepositoryProvider) {
        this.jwtUtils = jwtUtils;
        this.userRepository = userRepositoryProvider.getIfAvailable();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtUtils.validateToken(token)) {
                Long userId = jwtUtils.extractUserId(token);
                boolean tokenRevoked = false;
                if (userRepository != null && userId != null) {
                    var userOpt = userRepository.findById(userId);
                    if (userOpt.isPresent() && userOpt.get().getPasswordUpdatedAt() != null) {
                        Date issuedAt = jwtUtils.extractClaims(token).getIssuedAt();
                        Date pwdUpdated = Date.from(userOpt.get().getPasswordUpdatedAt().atZone(ZoneId.systemDefault()).toInstant());
                        if (issuedAt != null && issuedAt.before(pwdUpdated)) {
                            tokenRevoked = true;
                        }
                    }
                }
                if (!tokenRevoked) {
                    String email = jwtUtils.extractEmail(token);
                    String role = jwtUtils.extractRole(token);

                    UserPrincipal principal = new UserPrincipal(userId, email, role != null ? role : "USER");
                    SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + (role != null ? role : "USER"));
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, Collections.singletonList(authority));
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
