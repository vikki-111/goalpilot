package com.goalpilot.web;

import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.service.AuthService;
import com.goalpilot.service.ProfileService;
import com.goalpilot.web.dto.Dtos.LoginRequest;
import com.goalpilot.web.dto.Dtos.LoginResponse;
import com.goalpilot.web.dto.Dtos.ProfileDto;
import com.goalpilot.web.dto.Requests.DepartmentRequest;
import com.goalpilot.web.dto.Requests.ProfilePatch;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;
    private final ProfileService profiles;
    private final SecurityService security;

    public AuthController(AuthService auth, ProfileService profiles, SecurityService security) {
        this.auth = auth;
        this.profiles = profiles;
        this.security = security;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request.email(), request.password());
    }

    @GetMapping("/auth/me")
    public ProfileDto me() {
        return profiles.me(security.requireUser());
    }

    // Profiles live under the same controller because the frontend treats them as "auth".
    @GetMapping("/profiles")
    public List<ProfileDto> listProfiles() {
        return profiles.list(security.requireUser());
    }

    @GetMapping("/profiles/employees")
    public List<ProfileDto> employees() {
        security.assertManagerOrAdmin(security.requireUser());
        return profiles.employees();
    }

    @GetMapping("/profiles/reports")
    public List<ProfileDto> reports() {
        return profiles.reports(security.requireUser());
    }

    @GetMapping("/profiles/managers")
    public List<ProfileDto> managers() {
        security.assertManagerOrAdmin(security.requireUser());
        return profiles.managers();
    }

    @PatchMapping("/profiles/{id}")
    public ProfileDto updateProfile(@PathVariable UUID id, @RequestBody ProfilePatch patch) {
        CurrentUser actor = security.requireUser();
        return profiles.update(actor, id, patch);
    }

    /**
     * Department rename/removal helpers used by the org manager. The old client code
     * updated an arbitrary profile row; the server makes it an explicit admin operation.
     */
    @PostMapping("/profiles/departments/assign")
    public void assignDepartment(@RequestBody DepartmentRequest body) {
        profiles.assignDepartment(security.requireUser(), body.department());
    }

    @PostMapping("/profiles/departments/remove")
    public void removeDepartment(@RequestBody DepartmentRequest body) {
        profiles.clearDepartment(security.requireUser(), body.department());
    }
}
