package com.goalpilot.web.dto;

import com.goalpilot.domain.UomType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request contracts. These replace the {@code Map<String,Object>} + String-coercion
 * parsing that the controllers used to do: types are explicit, validation is declarative,
 * and a malformed payload yields a 400 instead of a 500.
 */
public final class Requests {

    private Requests() {}

    public record GoalRequest(
            @NotBlank String title,
            String description,
            @NotNull UomType uomType,
            BigDecimal targetValue,
            LocalDate targetDate,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal weightage,
            Boolean shared,
            Boolean readonlyTitle,
            Integer sortOrder,
            java.util.UUID thrustAreaId) {}

    /** Replace-all payload for a sheet, plus the single-goal create/bulk wrapper. */
    /** Optional fields are boxed so a minimal payload validates; defaults applied in the service. */
    public record GoalRowRequest(
            java.util.UUID sheetId,
            @NotBlank String title,
            String description,
            @NotNull UomType uomType,
            BigDecimal targetValue,
            LocalDate targetDate,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal weightage,
            Boolean shared,
            Boolean readonlyTitle,
            Integer sortOrder,
            java.util.UUID thrustAreaId) {}

    public record AchievementRequest(
            BigDecimal actualValue,
            LocalDate actualDate,
            com.goalpilot.domain.CheckinStatus status,
            BigDecimal score,
            String employeeNote) {}

    public record ProfilePatch(
            String fullName,
            String department,
            com.goalpilot.domain.UserRole role,
            java.util.UUID managerId) {}

    public record CycleRequest(
            String label,
            Integer year,
            LocalDate goalSettingOpens,
            LocalDate q1Opens,
            LocalDate q2Opens,
            LocalDate q3Opens,
            LocalDate q4Opens,
            Boolean isActive) {}

    public record EscalationRulePatch(Integer thresholdDays, Boolean isActive) {}

    public record SheetRequest(@NotNull java.util.UUID employeeId, @NotNull java.util.UUID cycleId) {}

    public record CommentRequest(@NotBlank String comment) {}

    public record DepartmentRequest(String department) {}

    public record ReturnRequest(@NotBlank String comment) {}
}
