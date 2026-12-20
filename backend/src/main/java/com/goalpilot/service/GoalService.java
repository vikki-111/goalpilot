package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.GoalDto;
import com.goalpilot.web.dto.Dtos.GoalSheetDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoalService {

    private final GoalRepository goals;
    private final GoalSheetRepository sheets;
    private final ThrustAreaRepository thrustAreas;
    private final ProfileRepository profiles;
    private final CycleRepository cycles;
    private final SecurityService security;
    private final AuditService audit;

    public GoalService(GoalRepository goals, GoalSheetRepository sheets, ThrustAreaRepository thrustAreas,
                       ProfileRepository profiles, CycleRepository cycles,
                       SecurityService security, AuditService audit) {
        this.goals = goals;
        this.sheets = sheets;
        this.thrustAreas = thrustAreas;
        this.profiles = profiles;
        this.cycles = cycles;
        this.security = security;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- sheets

    @Transactional(readOnly = true)
    public GoalSheetDto sheetForEmployee(CurrentUser actor, UUID employeeId, UUID cycleId) {
        Profile employee = profiles.findById(employeeId)
                .orElseThrow(() -> notFound("Employee"));
        security.assertCanAccessEmployee(actor, employee);
        return sheets.findByEmployeeIdAndCycleId(employeeId, cycleId)
                .map(GoalSheetDto::of)
                .orElseThrow(() -> notFound("Goal sheet"));
    }

    @Transactional(readOnly = true)
    public GoalSheetDto sheetById(CurrentUser actor, UUID sheetId) {
        GoalSheet sheet = requireSheet(sheetId);
        security.assertCanAccessEmployee(actor, sheet.getEmployee());
        return GoalSheetDto.of(sheet);
    }

    @Transactional(readOnly = true)
    public List<GoalSheetDto> pendingApprovalQueue(CurrentUser actor) {
        security.assertManagerOrAdmin(actor);
        var pending = List.of(GoalStatus.submitted);
        if (security.isAdmin(actor)) {
            return sheets.findByStatusInWithEmployee(pending).stream().map(GoalSheetDto::of).toList();
        }
        List<UUID> reportIds = profiles.findByManagerId(actor.id()).stream().map(Profile::getId).toList();
        if (reportIds.isEmpty()) return List.of();
        return sheets.findByEmployeeIdInAndStatusIn(reportIds, pending).stream()
                .map(GoalSheetDto::of).toList();
    }

    @Transactional(readOnly = true)
    public List<GoalSheetDto> sheetsForCycle(CurrentUser actor, UUID cycleId) {
        security.assertAdmin(actor);
        return sheets.findByCycleIdWithEmployee(cycleId).stream().map(GoalSheetDto::of).toList();
    }

    @Transactional
    public GoalSheetDto upsertSheet(CurrentUser actor, UUID employeeId, UUID cycleId, GoalStatus status) {
        Profile employee = profiles.findById(employeeId).orElseThrow(() -> notFound("Employee"));
        if (!employee.getId().equals(actor.id()) && !security.isAdmin(actor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Can only create your own sheet");
        }
        Cycle cycle = cycles.findById(cycleId).orElseThrow(() -> notFound("Cycle"));
        GoalStatus effective = status == null ? GoalStatus.draft : status;
        if (effective != GoalStatus.draft && effective != GoalStatus.submitted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New sheets must start draft or submitted");
        }
        return sheets.findByEmployeeIdAndCycleId(employeeId, cycleId)
                .map(existing -> {
                    existing.setStatus(effective);
                    return GoalSheetDto.of(sheets.save(existing));
                })
                .orElseGet(() -> GoalSheetDto.of(sheets.save(new GoalSheet(employee, cycle, effective))));
    }

    // ---------------------------------------------------------------- goals

    @Transactional(readOnly = true)
    public List<GoalDto> goalsForSheet(CurrentUser actor, UUID sheetId) {
        GoalSheet sheet = requireSheet(sheetId);
        security.assertCanAccessEmployee(actor, sheet.getEmployee());
        return goals.findBySheetIdOrderBySortOrder(sheetId).stream().map(GoalDto::of).toList();
    }

    /** Replace-all semantics matching the client's submit flow (delete then insert). */
    @Transactional
    public List<GoalDto> replaceGoals(CurrentUser actor, UUID sheetId, List<Map<String, Object>> rows) {
        GoalSheet sheet = requireSheet(sheetId);
        if (!security.canEditGoals(actor, sheet)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to edit this sheet");
        }
        List<Goal> before = goals.findBySheetIdOrderBySortOrder(sheetId);
        var snapshot = before.stream().map(GoalDto::of).toList();
        goals.deleteAll(before);
        List<Goal> saved = rows.stream().map(row -> toGoal(sheet, row)).toList();
        goals.saveAll(saved);
        if (sheet.getLockedAt() != null) {
            audit.record(actor, "goals", sheetId, "replace", snapshot,
                    saved.stream().map(GoalDto::of).toList());
        }
        return saved.stream().map(GoalDto::of).toList();
    }

    /** Append one goal to an existing sheet. */
    @Transactional
    public GoalDto createGoal(CurrentUser actor, Map<String, Object> row) {
        String sheetIdRaw = first(row, "sheetId", "sheet_id");
        if (sheetIdRaw == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sheetId is required");
        }
        GoalSheet sheet = requireSheet(UUID.fromString(sheetIdRaw));
        if (!security.canEditGoals(actor, sheet)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to add goals to this sheet");
        }
        Goal saved = goals.save(toGoal(sheet, row));
        if (sheet.getLockedAt() != null) {
            audit.record(actor, "goals", saved.getId(), "create", null, GoalDto.of(saved));
        }
        return GoalDto.of(saved);
    }

    @Transactional
    public GoalDto updateGoal(CurrentUser actor, UUID goalId, Map<String, Object> patch) {
        Goal goal = goals.findByIdWithSheetAndEmployee(goalId).orElseThrow(() -> notFound("Goal"));
        GoalSheet sheet = goal.getSheet();
        if (!security.canEditGoals(actor, sheet)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to edit this goal");
        }
        GoalDto before = GoalDto.of(goal);
        if (patch.containsKey("title") && !goal.isReadonlyTitle()) {
            goal.setTitle(String.valueOf(patch.get("title")));
        }
        if (patch.containsKey("description")) {
            goal.setDescription(patch.get("description") == null ? null : String.valueOf(patch.get("description")));
        }
        if (patch.containsKey("weightage") && patch.get("weightage") != null) {
            goal.setWeightage(new BigDecimal(String.valueOf(patch.get("weightage"))));
        }
        if (patch.containsKey("sortOrder") && patch.get("sortOrder") != null) {
            goal.setSortOrder(Integer.parseInt(String.valueOf(patch.get("sortOrder"))));
        }
        Goal saved = goals.save(goal);
        // Audit only changes to locked entities (fix #4 semantics, now explicit).
        if (sheet.getLockedAt() != null) {
            audit.record(actor, "goals", goalId, "update", before, GoalDto.of(saved));
        }
        return GoalDto.of(saved);
    }

    @Transactional
    public void deleteGoal(CurrentUser actor, UUID goalId) {
        Goal goal = goals.findByIdWithSheetAndEmployee(goalId).orElseThrow(() -> notFound("Goal"));
        if (!security.canEditGoals(actor, goal.getSheet())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete this goal");
        }
        GoalDto before = GoalDto.of(goal);
        goals.delete(goal);
        if (goal.getSheet().getLockedAt() != null) {
            audit.record(actor, "goals", goalId, "delete", before, null);
        }
    }

    // ---------------------------------------------------------------- approval

    @Transactional
    public GoalSheetDto submit(CurrentUser actor, UUID sheetId) {
        GoalSheet sheet = requireSheet(sheetId);
        if (!sheet.getEmployee().getId().equals(actor.id()) && !security.isAdmin(actor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee can submit this sheet");
        }
        if (sheet.getStatus() != GoalStatus.draft && sheet.getStatus() != GoalStatus.returned) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sheet is not in an editable state");
        }
        validateWeightage(goals.findBySheetIdOrderBySortOrder(sheetId));
        sheet.setStatus(GoalStatus.submitted);
        sheet.setSubmittedAt(Instant.now());
        sheet.setManagerComment(null);
        return GoalSheetDto.of(sheets.save(sheet));
    }

    @Transactional
    public GoalSheetDto approve(CurrentUser actor, UUID sheetId) {
        GoalSheet sheet = requireSheet(sheetId);
        security.assertCanApprove(actor, sheet);
        validateWeightage(goals.findBySheetIdOrderBySortOrder(sheetId));
        Profile approver = profiles.findById(actor.id()).orElseThrow(() -> notFound("Approver"));
        sheet.setStatus(GoalStatus.approved);
        sheet.setApprovedAt(Instant.now());
        sheet.setApprovedBy(approver);
        sheet.setLockedAt(Instant.now());
        return GoalSheetDto.of(sheets.save(sheet));
    }

    @Transactional
    public GoalSheetDto returnForRework(CurrentUser actor, UUID sheetId, String comment) {
        GoalSheet sheet = requireSheet(sheetId);
        security.assertCanReturn(actor, sheet);
        if (comment == null || comment.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A comment is required");
        }
        sheet.setStatus(GoalStatus.returned);
        sheet.setManagerComment(comment);
        return GoalSheetDto.of(sheets.save(sheet));
    }

    @Transactional
    public GoalSheetDto unlock(CurrentUser actor, UUID sheetId) {
        security.assertAdmin(actor);
        GoalSheet sheet = requireSheet(sheetId);
        if (sheet.getLockedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sheet is not locked");
        }
        GoalSheetDto before = GoalSheetDto.of(sheet);
        sheet.setLockedAt(null);
        sheet.setStatus(GoalStatus.approved);
        GoalSheetDto after = GoalSheetDto.of(sheets.save(sheet));
        audit.record(actor, "goal_sheets", sheetId, "unlock", before, after);
        return after;
    }

    // ---------------------------------------------------------------- helpers

    public GoalSheet requireSheet(UUID sheetId) {
        return sheets.findByIdWithEmployee(sheetId).orElseThrow(() -> notFound("Goal sheet"));
    }

    private void validateWeightage(List<Goal> sheetGoals) {
        if (sheetGoals.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one goal is required");
        }
        if (sheetGoals.size() > 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum 8 goals allowed");
        }
        BigDecimal total = sheetGoals.stream().map(Goal::getWeightage).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(new BigDecimal("100")) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Total weightage must equal 100 (currently " + total + ")");
        }
    }

    /** Reads a wire row that may be camelCase (API) or snake_case (existing client models). */
    private Goal toGoal(GoalSheet sheet, Map<String, Object> row) {
        String thrustRaw = first(row, "thrustAreaId", "thrust_area_id");
        ThrustArea thrust = thrustRaw == null ? null
                : thrustAreas.findById(UUID.fromString(thrustRaw)).orElse(null);

        BigDecimal weightage = decimal(first(row, "weightage"));
        int sortOrder = first(row, "sortOrder", "sort_order") == null ? 0
                : Integer.parseInt(first(row, "sortOrder", "sort_order"));
        UomType uom = first(row, "uomType", "uom_type") == null ? UomType.min
                : UomType.valueOf(first(row, "uomType", "uom_type"));
        BigDecimal target = decimal(first(row, "targetValue", "target_value"));
        String targetDateRaw = first(row, "targetDate", "target_date");
        java.time.LocalDate targetDate = targetDateRaw == null ? null
                : java.time.LocalDate.parse(targetDateRaw);
        boolean shared = Boolean.parseBoolean(String.valueOf(first(row, "isShared", "is_shared")));
        boolean readonly = Boolean.parseBoolean(
                String.valueOf(first(row, "isReadonlyTitle", "is_readonly_title")));
        String description = first(row, "description");

        return new Goal(sheet, thrust,
                String.valueOf(first(row, "title")),
                description,
                uom, target, targetDate, weightage == null ? BigDecimal.ZERO : weightage,
                shared, readonly, sortOrder);
    }

    private static String first(Map<String, Object> row, String... keys) {
        for (String key : keys) {
            Object value = row.get(key);
            if (value != null) return String.valueOf(value);
        }
        return null;
    }

    private static BigDecimal decimal(String raw) {
        return raw == null ? null : new BigDecimal(raw);
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }
}
