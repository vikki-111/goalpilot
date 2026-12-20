package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.GoalDto;
import com.goalpilot.web.dto.Requests.GoalRequest;
import com.goalpilot.web.dto.Requests.GoalRowRequest;
import com.goalpilot.web.dto.Dtos.GoalSheetDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.ArrayList;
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
                .orElseThrow(() -> NotFound.of("Employee"));
        security.assertCanAccessEmployee(actor, employee);
        return sheets.findByEmployeeIdAndCycleId(employeeId, cycleId)
                .map(GoalSheetDto::of)
                .orElseThrow(() -> NotFound.of("Goal sheet"));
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

    /**
     * Creates or returns the sheet for an employee/cycle. Sheets always start draft;
     * submission is a separate, validated transition (submit) so this path cannot skip
     * the weightage check.
     */
    @Transactional
    public GoalSheetDto upsertSheet(CurrentUser actor, UUID employeeId, UUID cycleId) {
        Profile employee = profiles.findById(employeeId).orElseThrow(() -> NotFound.of("Employee"));
        if (!employee.getId().equals(actor.id()) && !security.isAdmin(actor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Can only create your own sheet");
        }
        Cycle cycle = cycles.findById(cycleId).orElseThrow(() -> NotFound.of("Cycle"));
        return sheets.findByEmployeeIdAndCycleId(employeeId, cycleId)
                .map(GoalSheetDto::of)
                .orElseGet(() -> GoalSheetDto.of(
                        sheets.save(new GoalSheet(employee, cycle, GoalStatus.draft))));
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
    public List<GoalDto> replaceGoals(CurrentUser actor, UUID sheetId, List<GoalRowRequest> rows) {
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
    public GoalDto createGoal(CurrentUser actor, UUID sheetId, GoalRowRequest row) {
        GoalSheet sheet = requireSheet(sheetId);
        if (!security.canEditGoals(actor, sheet)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to add goals to this sheet");
        }
        Goal saved = goals.save(toGoal(sheet, row));
        if (sheet.getLockedAt() != null) {
            audit.record(actor, "goals", saved.getId(), "create", null, GoalDto.of(saved));
        }
        return GoalDto.of(saved);
    }

    /** Append several goals in one transaction (shared-goal push). All-or-nothing. */
    @Transactional
    public List<GoalDto> createGoals(CurrentUser actor, List<GoalRowRequest> rows) {
        List<GoalDto> created = new ArrayList<>();
        for (GoalRowRequest row : rows) {
            created.add(createGoal(actor, row.sheetId(), row));
        }
        return created;
    }

    @Transactional
    public GoalDto updateGoal(CurrentUser actor, UUID goalId, GoalRequest patch) {
        Goal goal = goals.findByIdWithSheetAndEmployee(goalId).orElseThrow(() -> NotFound.of("Goal"));
        GoalSheet sheet = goal.getSheet();
        if (!security.canEditGoals(actor, sheet)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to edit this goal");
        }
        GoalDto before = GoalDto.of(goal);
        if (patch.title() != null && !goal.isReadonlyTitle()) {
            goal.setTitle(patch.title());
        }
        if (patch.description() != null) {
            goal.setDescription(patch.description());
        } else if (Boolean.TRUE.equals(patch.clearDescription())) {
            goal.setDescription(null);
        }
        if (patch.weightage() != null) {
            if (patch.weightage().signum() < 0 || patch.weightage().compareTo(new BigDecimal("100")) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Weightage must be between 0 and 100");
            }
            goal.setWeightage(patch.weightage());
        }
        if (patch.sortOrder() != null) {
            goal.setSortOrder(patch.sortOrder());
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
        Goal goal = goals.findByIdWithSheetAndEmployee(goalId).orElseThrow(() -> NotFound.of("Goal"));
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
        security.assertCanReview(actor, sheet);
        validateWeightage(goals.findBySheetIdOrderBySortOrder(sheetId));
        Profile approver = profiles.findById(actor.id()).orElseThrow(() -> NotFound.of("Approver"));
        sheet.setStatus(GoalStatus.approved);
        sheet.setApprovedAt(Instant.now());
        sheet.setApprovedBy(approver);
        sheet.setLockedAt(Instant.now());
        return GoalSheetDto.of(sheets.save(sheet));
    }

    @Transactional
    public GoalSheetDto returnForRework(CurrentUser actor, UUID sheetId, String comment) {
        GoalSheet sheet = requireSheet(sheetId);
        security.assertCanReview(actor, sheet);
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
        return sheets.findByIdWithEmployee(sheetId).orElseThrow(() -> NotFound.of("Goal sheet"));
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

    private Goal toGoal(GoalSheet sheet, GoalRowRequest row) {
        ThrustArea thrust = row.thrustAreaId() == null ? null
                : thrustAreas.findById(row.thrustAreaId()).orElse(null);
        return new Goal(sheet, thrust, row.title(), row.description(), row.uomType(),
                row.targetValue(), row.targetDate(),
                row.weightage() == null ? BigDecimal.ZERO : row.weightage(),
                Boolean.TRUE.equals(row.shared()), Boolean.TRUE.equals(row.readonlyTitle()),
                row.sortOrder() == null ? 0 : row.sortOrder());
    }
}
