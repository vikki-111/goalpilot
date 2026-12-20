package com.goalpilot.security;

import com.goalpilot.repo.ProfileRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ProfileLookupAdapter implements ProfileLookup {

    private final ProfileRepository profiles;

    public ProfileLookupAdapter(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Override
    public Optional<Identity> findActive(UUID userId) {
        return profiles.findById(userId)
                .map(p -> new Identity(p.getId(), p.getEmail(), p.getRole()));
    }
}
