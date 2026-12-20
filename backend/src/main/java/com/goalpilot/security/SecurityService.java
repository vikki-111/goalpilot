package com.goalpilot.security;

import com.goalpilot.domain.GoalSheet;
import com.goalpilot.domain.Profile;
import com.goalpilot.domain.UserRole;
import com.goalpilot.repo.ProfileRepository;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Single home for the authorization rules that used to live in Postgres RLS policies.
 * Every "can this actor touch this entity?" question in the app is answered here, so the
 * rules are testable in isolation and cannot drift between controllers.
 */
@Service
public class SecurityService {

    private final ProfileRepository profiles;

    public SecurityService(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    public CurrentUser requireUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CurrentUser user)) {
            throw new AccessDeniedException("Not authenticated");
        }
        return user;
    }

    public boolean isAdmin(CurrentUser user) {
        return user.role() == UserRole.admin;
    }

    public boolean isManager(CurrentUser user) {
        return user.role() == UserRole.manager;
    }

    /** A manager "owns" an employee when the employee's manager_id points at them. */
    public boolean manages(CurrentUser manager, Profile employee) {
        return manager.role() == UserRole.manager
                && employee.getManager() != null
                && employee.getManager().getId().equals(manager.id());
    }

    /** May view/act on this employee's goal data: self, their manager, or an admin. */
    public boolean canAccessEmployee(CurrentUser user, Profile employee) {
        return isAdmin(user)
                || employee.getId().equals(user.id())
                || manages(user, employee);
    }

    public void assertCanAccessEmployee(CurrentUser user, Profile employee) {
        if (!canAccessEmployee(user, employee)) {
            throw new AccessDeniedException("Not allowed to access this employee's data");
        }
    }

    public void assertAdmin(CurrentUser user) {
        if (!isAdmin(user)) {
            throw new AccessDeniedException("Admin only");
        }
    }

    public void assertManagerOrAdmin(CurrentUser user) {
        if (!isAdmin(user) && !isManager(user)) {
            throw new AccessDeniedException("Manager or admin only");
        }
    }

    /**
     * Approval gate (fix #2): only the employee's manager or an admin may approve, and
     * only from "submitted". Employees may never stamp approval metadata on themselves.
     */
    public void assertCanApprove(CurrentUser user, GoalSheet sheet) {
        boolean allowed = isAdmin(user) || manages(user, sheet.getEmployee());
        if (!allowed) {
            throw new AccessDeniedException("Only the employee's manager or an admin may approve a goal sheet");
        }
        if (sheet.getStatus() != com.goalpilot.domain.GoalStatus.submitted) {
            throw new IllegalStateException("Only submitted goal sheets can be approved");
        }
    }

    public void assertCanReturn(CurrentUser user, GoalSheet sheet) {
        boolean allowed = isAdmin(user) || manages(user, sheet.getEmployee());
        if (!allowed) {
            throw new AccessDeniedException("Only the employee's manager or an admin may return a goal sheet");
        }
        if (sheet.getStatus() != com.goalpilot.domain.GoalStatus.submitted) {
            throw new IllegalStateException("Only submitted goal sheets can be returned");
        }
    }

    /**
     * Privilege-escalation gate (fix #1): role and manager_id are admin-only changes.
     * Mirrors the database trigger in supabase/schema.sql.
     */
    public void assertCanChangePrivilegedProfileFields(CurrentUser user,
                                                       UserRole newRole,
                                                       UUID newManagerId,
                                                       Profile existing) {
        boolean roleChanged = newRole != null && newRole != existing.getRole();
        boolean managerChanged = newManagerId != null
                && (existing.getManager() == null || !existing.getManager().getId().equals(newManagerId));
        if ((roleChanged || managerChanged) && !isAdmin(user)) {
            throw new AccessDeniedException("Only admins may change role or manager_id");
        }
    }

    /** A locked sheet is immutable except through the explicit admin unlock path. */
    public void assertNotLocked(GoalSheet sheet) {
        if (sheet.getLockedAt() != null) {
            throw new IllegalStateException("Goal sheet is locked");
        }
    }

    public boolean canEditGoals(CurrentUser user, GoalSheet sheet) {
        // Locked sheets stay editable by the employee's manager and by admins; every such
        // change is audited. Employees lose edit access once the sheet is locked.
        if (sheet.getLockedAt() != null) {
            return isAdmin(user) || manages(user, sheet.getEmployee());
        }
        return isAdmin(user) || sheet.getEmployee().getId().equals(user.id());
    }
}
