package com.goalpilot.service;

import com.goalpilot.domain.AppUser;
import com.goalpilot.domain.Profile;
import com.goalpilot.repo.AppUserRepository;
import com.goalpilot.repo.ProfileRepository;
import com.goalpilot.security.JwtService;
import com.goalpilot.web.dto.Dtos.LoginResponse;
import com.goalpilot.web.dto.Dtos.ProfileDto;
import com.goalpilot.web.dto.Dtos.UserDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final ProfileRepository profiles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(AppUserRepository users, ProfileRepository profiles,
                       PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.profiles = profiles;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String email, String password) {
        AppUser user = users.findByEmailIgnoreCase(email)
                .filter(u -> encoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        Profile profile = profiles.findById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Profile missing"));

        String token = jwt.issue(user.getId(), user.getEmail());
        return new LoginResponse(token, new UserDto(user.getId(), user.getEmail()), ProfileDto.of(profile));
    }
}
