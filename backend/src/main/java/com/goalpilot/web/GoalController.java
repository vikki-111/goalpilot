package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.GoalService;
import com.goalpilot.web.dto.Dtos.GoalDto;
import com.goalpilot.web.dto.Requests.GoalRequest;
import com.goalpilot.web.dto.Requests.GoalRowRequest;
import com.goalpilot.web.dto.Requests.ReturnRequest;
import com.goalpilot.web.dto.Requests.SheetRequest;
import jakarta.validation.Valid;
import com.goalpilot.web.dto.Dtos.GoalSheetDto;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class GoalController {

    private final GoalService goals;
    private final SecurityService security;

    public GoalController(GoalService goals, SecurityService security) {
        this.goals = goals;
        this.security = security;
    }

    @GetMapping("/goal-sheets/employee/{employeeId}/cycle/{cycleId}")
    public GoalSheetDto sheetFor(@PathVariable UUID employeeId, @PathVariable UUID cycleId) {
        return goals.sheetForEmployee(security.requireUser(), employeeId, cycleId);
    }

    /** One sheet by id, used by the approval review screen. */
    @GetMapping("/goal-sheets/{id}")
    public GoalSheetDto sheetById(@PathVariable UUID id) {
        return goals.sheetById(security.requireUser(), id);
    }

    @PostMapping("/goal-sheets")
    public GoalSheetDto upsert(@Valid @RequestBody SheetRequest body) {
        return goals.upsertSheet(security.requireUser(), body.employeeId(), body.cycleId());
    }

    @GetMapping("/goal-sheets/approval-queue")
    public List<GoalSheetDto> approvalQueue() {
        return goals.pendingApprovalQueue(security.requireUser());
    }

    @GetMapping("/goal-sheets/cycle/{cycleId}")
    public List<GoalSheetDto> cycleSheets(@PathVariable UUID cycleId) {
        return goals.sheetsForCycle(security.requireUser(), cycleId);
    }

    @PostMapping("/goal-sheets/{id}/submit")
    public GoalSheetDto submit(@PathVariable UUID id) {
        return goals.submit(security.requireUser(), id);
    }

    @PostMapping("/goal-sheets/{id}/approve")
    public GoalSheetDto approve(@PathVariable UUID id) {
        return goals.approve(security.requireUser(), id);
    }

    @PostMapping("/goal-sheets/{id}/return")
    public GoalSheetDto returnForRework(@PathVariable UUID id, @RequestBody ReturnRequest request) {
        return goals.returnForRework(security.requireUser(), id, request.comment());
    }

    @PostMapping("/goal-sheets/{id}/unlock")
    public GoalSheetDto unlock(@PathVariable UUID id) {
        return goals.unlock(security.requireUser(), id);
    }

    @GetMapping("/goals/sheet/{sheetId}")
    public List<GoalDto> goalsForSheet(@PathVariable UUID sheetId) {
        return goals.goalsForSheet(security.requireUser(), sheetId);
    }

    /** Bulk append in one transaction (shared-goal push). */
    @PostMapping("/goals/bulk")
    public List<GoalDto> createGoals(@Valid @RequestBody List<GoalRowRequest> rows) {
        return goals.createGoals(security.requireUser(), rows);
    }

    /** Append one goal to a sheet (does not touch the sheet's other goals). */
    @PostMapping("/goals")
    public GoalDto createGoal(@Valid @RequestBody GoalRowRequest row) {
        return goals.createGoal(security.requireUser(), row.sheetId(), row);
    }

    @PutMapping("/goals/sheet/{sheetId}")
    public List<GoalDto> replaceGoals(@PathVariable UUID sheetId, @Valid @RequestBody List<GoalRowRequest> rows) {
        return goals.replaceGoals(security.requireUser(), sheetId, rows);
    }

    @PatchMapping("/goals/{id}")
    public GoalDto updateGoal(@PathVariable UUID id, @RequestBody GoalRequest patch) {
        return goals.updateGoal(security.requireUser(), id, patch);
    }

    @DeleteMapping("/goals/{id}")
    public void deleteGoal(@PathVariable UUID id) {
        goals.deleteGoal(security.requireUser(), id);
    }


}
