package com.goalpilot.service;

import com.goalpilot.domain.Profile;
import com.goalpilot.domain.UserRole;
import com.goalpilot.repo.ProfileRepository;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.ProfileDto;
import com.goalpilot.web.dto.Requests.ProfilePatch;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfileService {

    private final ProfileRepository profiles;
    private final SecurityService security;

    public ProfileService(ProfileRepository profiles, SecurityService security) {
        this.profiles = profiles;
        this.security = security;
    }

    @Transactional(readOnly = true)
    public ProfileDto me(CurrentUser user) {
        return profiles.findByIdWithManager(user.id())
                .map(ProfileDto::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));
    }

    @Transactional(readOnly = true)
    public List<ProfileDto> list(CurrentUser user) {
        // The app only ever lists the full directory for admins/managers (org views).
        security.assertManagerOrAdmin(user);
        return profiles.findAllWithManager().stream().map(ProfileDto::of).toList();
    }

    @Transactional(readOnly = true)
    public List<ProfileDto> employees() {
        return profiles.findByRole(UserRole.employee).stream().map(ProfileDto::of).toList();
    }

    /** Direct reports of the caller (admins get every employee). Review fix B4. */
    @Transactional(readOnly = true)
    public List<ProfileDto> reports(CurrentUser actor) {
        security.assertManagerOrAdmin(actor);
        List<Profile> reports = security.isAdmin(actor)
                ? profiles.findByRole(UserRole.employee)
                : profiles.findByManagerId(actor.id());
        return reports.stream().map(ProfileDto::of).toList();
    }

    @Transactional(readOnly = true)
    public List<ProfileDto> managers() {
        return profiles.findByRole(UserRole.manager).stream().map(ProfileDto::of).toList();
    }

    /**
     * Two distinct paths share this endpoint:
     *  - self-service: full_name / department on your own row
     *  - admin: role / manager_id / department on any row
     * Anything touching role or manager_id is admin-only (fix #1).
     */
    @Transactional
    public ProfileDto update(CurrentUser actor, UUID targetId, ProfilePatch patch) {
        Profile target = profiles.findByIdWithManager(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));

        boolean self = actor.id().equals(targetId);
        if (!self) {
            security.assertAdmin(actor);
        }

        UserRole newRole = patch.role() == null ? target.getRole() : patch.role();
        security.assertCanChangePrivilegedProfileFields(actor, newRole, patch.managerId(), target);

        if (patch.fullName() != null && self) {
            target.setFullName(patch.fullName());
        }
        if (patch.department() != null) {
            target.setDepartment(patch.department());
        }
        if (newRole != target.getRole()) {
            target.setRole(newRole);
        }
        if (patch.managerId() != null) {
            target.setManager(profiles.findById(patch.managerId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Manager not found")));
        }

        return ProfileDto.of(profiles.save(target));
    }

    /** Assigns a department label to the first profile that has none (org manager helper). */
    @Transactional
    public void assignDepartment(CurrentUser actor, String department) {
        security.assertAdmin(actor);
        profiles.findAllWithManager().stream()
                .filter(p -> p.getDepartment() == null)
                .findFirst()
                .ifPresent(p -> {
                    p.setDepartment(department);
                    profiles.save(p);
                });
    }

    /** Clears a department label from every profile that uses it. */
    @Transactional
    public void clearDepartment(CurrentUser actor, String department) {
        security.assertAdmin(actor);
        profiles.findAllWithManager().stream()
                .filter(p -> department.equals(p.getDepartment()))
                .forEach(p -> {
                    p.setDepartment(null);
                    profiles.save(p);
                });
    }
}
