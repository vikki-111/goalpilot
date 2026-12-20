package com.goalpilot.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final com.goalpilot.repo.ProfileRepository profiles;

    public JwtAuthenticationFilter(JwtService jwtService, com.goalpilot.repo.ProfileRepository profiles) {
        this.jwtService = jwtService;
        this.profiles = profiles;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            UUID userId = jwtService.parseUserId(header.substring(7));
            if (userId != null) {
                profiles.findById(userId).ifPresent(profile -> {
                    CurrentUser principal = new CurrentUser(profile.getId(), profile.getEmail(), profile.getRole());
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + profile.getRole().name().toUpperCase()));
                    var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                });
            }
        }
        chain.doFilter(request, response);
    }
}
