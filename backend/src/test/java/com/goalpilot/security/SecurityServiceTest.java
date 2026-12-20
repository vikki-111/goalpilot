package com.goalpilot.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.goalpilot.domain.*;
import com.goalpilot.repo.ProfileRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Unit tests for the rules that used to be Postgres RLS policies. These are the security
 * invariants the migration must never lose.
 */
class SecurityServiceTest {

    private final ProfileRepository profiles = org.mockito.Mockito.mock(ProfileRepository.class);
    private SecurityService security;

    private final UUID adminId = UUID.randomUUID();
    private final UUID managerId = UUID.randomUUID();
    private final UUID otherManagerId = UUID.randomUUID();
    private final UUID employeeId = UUID.randomUUID();

    private Profile admin;
    private Profile manager;
    private Profile employee;

    @BeforeEach
    void setUp() {
        security = new SecurityService(profiles);
        admin = profile(adminId, UserRole.admin, null);
        manager = profile(managerId, UserRole.manager, null);
        employee = profile(employeeId, UserRole.employee, manager);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Profile profile(UUID id, UserRole role, Profile manager) {
        Profile p = org.mockito.Mockito.mock(Profile.class);
        when(p.getId()).thenReturn(id);
        when(p.getRole()).thenReturn(role);
        when(p.getManager()).thenReturn(manager);
        when(p.getEmail()).thenReturn(id + "@demo.com");
        return p;
    }

    private CurrentUser actAs(UUID id, UserRole role) {
        CurrentUser user = new CurrentUser(id, id + "@demo.com", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null,
                        java.util.List.of(new SimpleGrantedAuthority("ROLE_" + role.name().toUpperCase()))));
        return user;
    }

    // ---- privilege escalation (fix #1) ----

    @Test
    void employeeCannotChangeOwnRole() {
        CurrentUser employeeUser = actAs(employeeId, UserRole.employee);
        assertThatThrownBy(() ->
                security.assertCanChangePrivilegedProfileFields(employeeUser, UserRole.admin, null, employee))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only admins");
    }

    @Test
    void employeeCannotReassignOwnManager() {
        CurrentUser employeeUser = actAs(employeeId, UserRole.employee);
        assertThatThrownBy(() ->
                security.assertCanChangePrivilegedProfileFields(employeeUser, UserRole.employee,
                        otherManagerId, employee))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void employeeMayEditNonPrivilegedFields() {
        CurrentUser employeeUser = actAs(employeeId, UserRole.employee);
        // role unchanged, manager unchanged -> allowed
        security.assertCanChangePrivilegedProfileFields(employeeUser, UserRole.employee,
                managerId, employee);
    }

    @Test
    void adminMayChangeRoleAndManager() {
        CurrentUser adminUser = actAs(adminId, UserRole.admin);
        security.assertCanChangePrivilegedProfileFields(adminUser, UserRole.manager, otherManagerId, employee);
        security.assertCanChangePrivilegedProfileFields(adminUser, UserRole.admin, null, employee);
    }

    // ---- approval gate (fix #2) ----

    @Test
    void employeeCannotApproveOwnSheet() {
        CurrentUser employeeUser = actAs(employeeId, UserRole.employee);
        GoalSheet sheet = sheet(employee, GoalStatus.submitted);
        assertThatThrownBy(() -> security.assertCanReview(employeeUser, sheet))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("manager or an admin");
    }

    @Test
    void managerOfEmployeeCanApprove() {
        CurrentUser managerUser = actAs(managerId, UserRole.manager);
        security.assertCanReview(managerUser, sheet(employee, GoalStatus.submitted));
    }

    @Test
    void unrelatedManagerCannotApprove() {
        CurrentUser otherManager = actAs(otherManagerId, UserRole.manager);
        assertThatThrownBy(() -> security.assertCanReview(otherManager, sheet(employee, GoalStatus.submitted)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void adminCanApproveAnySheet() {
        CurrentUser adminUser = actAs(adminId, UserRole.admin);
        security.assertCanReview(adminUser, sheet(employee, GoalStatus.submitted));
    }

    @Test
    void onlySubmittedSheetsCanBeApproved() {
        CurrentUser managerUser = actAs(managerId, UserRole.manager);
        assertThatThrownBy(() -> security.assertCanReview(managerUser, sheet(employee, GoalStatus.draft)))
                .isInstanceOf(IllegalStateException.class);
    }

    // ---- data visibility ----

    @Test
    void managerSeesOnlyDirectReports() {
        CurrentUser managerUser = actAs(managerId, UserRole.manager);
        assertThat(security.canAccessEmployee(managerUser, employee)).isTrue();

        Profile stranger = profile(UUID.randomUUID(), UserRole.employee,
                profile(otherManagerId, UserRole.manager, null));
        assertThat(security.canAccessEmployee(managerUser, stranger)).isFalse();
    }

    @Test
    void employeeCannotReadAnotherEmployee() {
        CurrentUser employeeUser = actAs(employeeId, UserRole.employee);
        Profile peer = profile(UUID.randomUUID(), UserRole.employee, manager);
        assertThat(security.canAccessEmployee(employeeUser, peer)).isFalse();
    }

    // ---- locked sheets ----

    @Test
    void lockedSheetIsImmutableForEmployeeButNotManager() {
        // Locks are expressed by lockedAt, not by a separate status value.
        GoalSheet locked = sheet(employee, GoalStatus.approved);
        when(locked.getLockedAt()).thenReturn(java.time.Instant.now());

        assertThat(security.canEditGoals(actAs(employeeId, UserRole.employee), locked)).isFalse();
        assertThat(security.canEditGoals(actAs(managerId, UserRole.manager), locked)).isTrue();
        assertThat(security.canEditGoals(actAs(adminId, UserRole.admin), locked)).isTrue();
    }

    private GoalSheet sheet(Profile owner, GoalStatus status) {
        GoalSheet sheet = org.mockito.Mockito.mock(GoalSheet.class);
        when(sheet.getEmployee()).thenReturn(owner);
        when(sheet.getStatus()).thenReturn(status);
        when(sheet.getId()).thenReturn(UUID.randomUUID());
        return sheet;
    }
}
