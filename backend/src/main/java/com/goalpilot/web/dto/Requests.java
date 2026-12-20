package com.goalpilot.web.dto;

import com.goalpilot.domain.UomType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Request contracts. These replace the {@code Map<String,Object>} + String-coercion
 * parsing the controllers used to do: types are explicit, validation is declarative,
 * and a malformed payload yields a 400 instead of a 500.
 */
public final class Requests {

    private Requests() {}

    /**
     * Partial goal update. Null fields are unchanged; clearing an optional value is
     * explicit (clearDescription) because the wire cannot distinguish absent from null.
     */
    public record GoalRequest(
            String title,
            String description,
            UomType uomType,
            BigDecimal targetValue,
            LocalDate targetDate,
            @DecimalMin("0") @DecimalMax("100") BigDecimal weightage,
            Boolean shared,
            Boolean readonlyTitle,
            Integer sortOrder,
            UUID thrustAreaId,
            Boolean clearDescription) {}

    /** One goal row for create/bulk/replace; optional fields are defaulted in the service. */
    public record GoalRowRequest(
            UUID sheetId,
            @NotBlank String title,
            String description,
            @NotNull UomType uomType,
            BigDecimal targetValue,
            LocalDate targetDate,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal weightage,
            Boolean shared,
            Boolean readonlyTitle,
            Integer sortOrder,
            UUID thrustAreaId) {}

    public record AchievementRequest(
            BigDecimal actualValue,
            LocalDate actualDate,
            com.goalpilot.domain.CheckinStatus status,
            BigDecimal score,
            String employeeNote) {}

    /**
     * Partial profile update. Role and manager_id changes are admin-only (checked in the
     * service). Clearing a nullable value is explicit via clearManager/clearDepartment.
     */
    public record ProfilePatch(
            String fullName,
            String department,
            com.goalpilot.domain.UserRole role,
            UUID managerId,
            Boolean clearManager,
            Boolean clearDepartment) {}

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

    public record SheetRequest(@NotNull UUID employeeId, @NotNull UUID cycleId) {}

    public record CommentRequest(@NotBlank String comment) {}

    public record ReturnRequest(@NotBlank String comment) {}
}
