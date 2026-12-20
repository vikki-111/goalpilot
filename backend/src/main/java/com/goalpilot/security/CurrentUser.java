package com.goalpilot.security;

import com.goalpilot.domain.UserRole;
import java.util.UUID;

/**
 * Authenticated principal placed in the SecurityContext by {@link JwtAuthenticationFilter}.
 */
public record CurrentUser(UUID id, String email, UserRole role) {
}
