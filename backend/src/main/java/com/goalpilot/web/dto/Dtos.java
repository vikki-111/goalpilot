package com.goalpilot.web.dto;

import com.goalpilot.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Response shapes. Records keep the wire contract explicit and immutable. */
public final class Dtos {

    private Dtos() {}

    public record LoginRequest(String email, String password) {}

    public record LoginResponse(String token, UserDto user, ProfileDto profile) {}

    public record UserDto(UUID id, String email) {}

    public record ProfileDto(UUID id, String fullName, String email, UserRole role,
                             String department, UUID managerId, String managerName) {
        public static ProfileDto of(Profile p) {
            return new ProfileDto(
                    p.getId(), p.getFullName(), p.getEmail(), p.getRole(), p.getDepartment(),
                    p.getManager() == null ? null : p.getManager().getId(),
                    p.getManager() == null ? null : p.getManager().getFullName());
        }
    }

    public record CycleDto(UUID id, int year, String label, LocalDate goalSettingOpens,
                           LocalDate q1Opens, LocalDate q2Opens, LocalDate q3Opens, LocalDate q4Opens,
                           boolean isActive) {
        public static CycleDto of(Cycle c) {
            return new CycleDto(c.getId(), c.getYear(), c.getLabel(), c.getGoalSettingOpens(),
                    c.getQ1Opens(), c.getQ2Opens(), c.getQ3Opens(), c.getQ4Opens(), c.isActive());
        }
    }

    public record ThrustAreaDto(UUID id, String name, UUID cycleId) {
        public static ThrustAreaDto of(ThrustArea t) {
            return new ThrustAreaDto(t.getId(), t.getName(), t.getCycle() == null ? null : t.getCycle().getId());
        }
    }

    public record GoalDto(UUID id, UUID sheetId, UUID thrustAreaId, String thrustAreaName,
                          String title, String description, UomType uomType, BigDecimal targetValue,
                          LocalDate targetDate, BigDecimal weightage, boolean isShared,
                          UUID sharedParentId, boolean isReadonlyTitle, int sortOrder) {
        public static GoalDto of(Goal g) {
            return new GoalDto(g.getId(), g.getSheet().getId(),
                    g.getThrustArea() == null ? null : g.getThrustArea().getId(),
                    g.getThrustArea() == null ? null : g.getThrustArea().getName(),
                    g.getTitle(), g.getDescription(), g.getUomType(), g.getTargetValue(),
                    g.getTargetDate(), g.getWeightage(), g.isShared(),
                    g.getSharedParent() == null ? null : g.getSharedParent().getId(),
                    g.isReadonlyTitle(), g.getSortOrder());
        }
    }

    public record GoalSheetDto(UUID id, UUID employeeId, String employeeName, String department,
                               UUID cycleId, GoalStatus status, Instant submittedAt, Instant approvedAt,
                               UUID approvedBy, String managerComment, Instant lockedAt, Instant createdAt) {
        public static GoalSheetDto of(GoalSheet s) {
            return new GoalSheetDto(s.getId(), s.getEmployee().getId(), s.getEmployee().getFullName(),
                    s.getEmployee().getDepartment(), s.getCycle().getId(), s.getStatus(),
                    s.getSubmittedAt(), s.getApprovedAt(),
                    s.getApprovedBy() == null ? null : s.getApprovedBy().getId(),
                    s.getManagerComment(), s.getLockedAt(), s.getCreatedAt());
        }
    }

    public record AchievementDto(UUID id, UUID goalId, Quarter quarter, UUID cycleId,
                                 BigDecimal actualValue, LocalDate actualDate, CheckinStatus status,
                                 BigDecimal score, String employeeNote, Instant submittedAt) {
        public static AchievementDto of(Achievement a) {
            return new AchievementDto(a.getId(), a.getGoal().getId(), a.getQuarter(),
                    a.getCycle() == null ? null : a.getCycle().getId(),
                    a.getActualValue(), a.getActualDate(), a.getStatus(), a.getScore(),
                    a.getEmployeeNote(), a.getSubmittedAt());
        }
    }

    public record CheckinCommentDto(UUID id, UUID achievementId, UUID managerId, String managerName,
                                    String comment, Instant createdAt) {
        public static CheckinCommentDto of(CheckinComment c) {
            return new CheckinCommentDto(c.getId(), c.getAchievement().getId(), c.getManager().getId(),
                    c.getManager().getFullName(), c.getComment(), c.getCreatedAt());
        }
    }

    public record AuditLogDto(UUID id, UUID actorId, String actorName, String entityType, UUID entityId,
                              String action, Object beforeState, Object afterState, Instant createdAt) {}

    public record EscalationRuleDto(UUID id, String ruleType, int thresholdDays, boolean isActive) {
        public static EscalationRuleDto of(EscalationRule r) {
            return new EscalationRuleDto(r.getId(), r.getRuleType(), r.getThresholdDays(), r.isActive());
        }
    }

    public record EscalationLogDto(UUID id, String ruleType, UUID employeeId, String employeeName,
                                   UUID managerId, String managerName, UUID cycleId, Quarter quarter,
                                   int escalationLevel, boolean resolved, Instant createdAt) {
        public static EscalationLogDto of(EscalationLog l) {
            return new EscalationLogDto(l.getId(), l.getRuleType(), l.getEmployee().getId(),
                    l.getEmployee().getFullName(),
                    l.getManager() == null ? null : l.getManager().getId(),
                    l.getManager() == null ? null : l.getManager().getFullName(),
                    l.getCycle().getId(), l.getQuarter(), l.getEscalationLevel(), l.isResolved(),
                    l.getCreatedAt());
        }
    }

    /** Collections of chart points; the frontend keeps its existing chart code. */
    public record QoQPoint(String quarter, java.util.Map<String, Integer> scores) {}
    public record HeatmapRow(String employee, String department,
                             Integer q1, Integer q2, Integer q3, Integer q4) {}
    public record NamedCount(String name, int value) {}
    public record Distribution(NamedCount[] byThrust, NamedCount[] byUom) {}
    public record ManagerEffectiveness(String name, int percentage, int completed, int total) {}
}
