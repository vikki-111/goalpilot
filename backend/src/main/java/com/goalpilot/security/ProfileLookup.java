package com.goalpilot.security;

import com.goalpilot.domain.UserRole;
import java.util.Optional;
import java.util.UUID;

/**
 * Narrow read contract the JWT filter needs, separated from ProfileRepository so
 * the security layer does not depend on the full persistence API.
 */
public interface ProfileLookup {

    record Identity(UUID id, String email, UserRole role) {}

    Optional<Identity> findActive(UUID userId);
}
