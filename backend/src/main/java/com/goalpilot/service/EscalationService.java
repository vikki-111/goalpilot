package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.EscalationLogDto;
import com.goalpilot.web.dto.Dtos.EscalationRuleDto;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EscalationService {

    private final EscalationRuleRepository rules;
    private final EscalationLogRepository log;
    private final GoalSheetRepository sheets;
    private final GoalRepository goals;
    private final AchievementRepository achievements;
    private final ProfileRepository profiles;
    private final CycleRepository cycles;
    private final SecurityService security;

    public EscalationService(EscalationRuleRepository rules, EscalationLogRepository log,
                             GoalSheetRepository sheets, GoalRepository goals,
                             AchievementRepository achievements, ProfileRepository profiles,
                             CycleRepository cycles, SecurityService security) {
        this.rules = rules;
        this.log = log;
        this.sheets = sheets;
        this.goals = goals;
        this.achievements = achievements;
        this.profiles = profiles;
        this.cycles = cycles;
        this.security = security;
    }

    @Transactional(readOnly = true)
    public List<EscalationRuleDto> listRules() {
        return rules.findAll().stream().map(EscalationRuleDto::of).toList();
    }

    @Transactional
    public EscalationRuleDto updateRule(CurrentUser actor, UUID ruleId, Integer thresholdDays, Boolean active) {
        security.assertAdmin(actor);
        EscalationRule rule = rules.findById(ruleId).orElseThrow(() -> notFound("Rule"));
        if (thresholdDays != null && thresholdDays >= 1) rule.setThresholdDays(thresholdDays);
        if (active != null) rule.setActive(active);
        return EscalationRuleDto.of(rules.save(rule));
    }

    @Transactional(readOnly = true)
    public List<EscalationLogDto> log(CurrentUser actor) {
        if (security.isAdmin(actor)) {
            return log.findAllWithPeople().stream().map(EscalationLogDto::of).toList();
        }
        if (security.isManager(actor)) {
            return log.findForManager(actor.id()).stream().map(EscalationLogDto::of).toList();
        }
        return log.findByEmployeeIdOrderByCreatedAtDesc(actor.id()).stream().map(EscalationLogDto::of).toList();
    }

    @Transactional
    public void resolve(CurrentUser actor, UUID logId) {
        security.assertAdmin(actor);
        EscalationLog entry = log.findById(logId).orElseThrow(() -> notFound("Escalation log"));
        entry.setResolved(true);
        log.save(entry);
    }

    /** Run the scan for the active cycle. Admin-triggered. */
    @Transactional
    public ScanResult scan(CurrentUser actor) {
        security.assertAdmin(actor);
        Cycle cycle = cycles.findFirstByActiveTrueOrderByCreatedAtDesc()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No active cycle"));
        int created = 0;
        int updated = 0;
        Instant now = Instant.now();
        Quarter currentQuarter = activeQuarter(cycle, now);

        for (EscalationRule rule : rules.findByActiveTrue()) {
            switch (rule.getRuleType()) {
                case "goal_not_submitted" -> {
                    for (GoalSheet sheet : sheets.findByCycleIdWithEmployee(cycle.getId())) {
                        if (sheet.getStatus() != GoalStatus.draft && sheet.getStatus() != GoalStatus.returned) continue;
                        int level = level(rule.getThresholdDays(),
                                cycle.getGoalSettingOpens().atStartOfDay().toInstant(java.time.ZoneOffset.UTC), now);
                        if (level == 0) continue;
                        Outcome o = upsert(rule, sheet.getEmployee(), managerOf(sheet.getEmployee()),
                                cycle, null, level);
                        created += o.created ? 1 : 0;
                        updated += o.updated ? 1 : 0;
                    }
                }
                case "goal_not_approved" -> {
                    for (GoalSheet sheet : sheets.findByCycleIdWithEmployee(cycle.getId())) {
                        if (sheet.getStatus() != GoalStatus.submitted) continue;
                        Instant event = sheet.getSubmittedAt() != null ? sheet.getSubmittedAt() : sheet.getCreatedAt();
                        int level = level(rule.getThresholdDays(), event, now);
                        if (level == 0) continue;
                        Outcome o = upsert(rule, sheet.getEmployee(), managerOf(sheet.getEmployee()),
                                cycle, null, level);
                        created += o.created ? 1 : 0;
                        updated += o.updated ? 1 : 0;
                    }
                }
                case "checkin_not_completed" -> {
                    if (currentQuarter == null) continue;
                    LocalDate opens = quarterOpen(cycle, currentQuarter);
                    int level = level(rule.getThresholdDays(),
                            opens.atStartOfDay().toInstant(java.time.ZoneOffset.UTC), now);
                    if (level == 0) continue;
                    for (Profile employee : profiles.findByRole(UserRole.employee)) {
                        if (hasSubmittedAchievement(employee, currentQuarter, cycle)) continue;
                        Outcome o = upsert(rule, employee, employee.getManager(), cycle, currentQuarter, level);
                        created += o.created ? 1 : 0;
                        updated += o.updated ? 1 : 0;
                    }
                }
                default -> { /* unknown rule types are ignored, never crash the scan */ }
            }
        }
        return new ScanResult(created, updated);
    }

    /**
     * Fix #6: achievements has no employee_id. Resolve the employee through
     * achievements -> goals -> goal_sheets instead of querying a phantom column.
     */
    private boolean hasSubmittedAchievement(Profile employee, Quarter quarter, Cycle cycle) {
        return achievements.countSubmittedForEmployee(employee.getId(), quarter, cycle.getId()) > 0;
    }

    private Outcome upsert(EscalationRule rule, Profile employee, Profile manager, Cycle cycle,
                           Quarter quarter, int level) {
        List<EscalationLog> live = quarter == null
                ? log.findLiveForCycle(rule.getRuleType(), employee.getId(), cycle.getId())
                : log.findLiveForQuarter(rule.getRuleType(), employee.getId(), cycle.getId(), quarter);
        if (!live.isEmpty()) {
            EscalationLog entry = live.get(0);
            if (entry.getEscalationLevel() >= level) return new Outcome(false, false);
            entry.setEscalationLevel(level);
            log.save(entry);
            return new Outcome(false, true);
        }
        log.save(new EscalationLog(rule.getRuleType(), employee, manager, cycle, quarter, level));
        return new Outcome(true, false);
    }

    private Profile managerOf(Profile employee) {
        return employee.getManager();
    }

    /** 0 = below threshold; 1..3 = escalation level (matches the old checkEscalations). */
    static int level(int thresholdDays, Instant from, Instant now) {
        long days = ChronoUnit.DAYS.between(from, now);
        if (days < thresholdDays) return 0;
        if (days < thresholdDays * 2L) return 1;
        if (days < thresholdDays * 3L) return 2;
        return 3;
    }

    static Quarter activeQuarter(Cycle cycle, Instant now) {
        LocalDate today = now.atZone(java.time.ZoneOffset.UTC).toLocalDate();
        if (!today.isBefore(cycle.getQ4Opens())) return Quarter.Q4;
        if (!today.isBefore(cycle.getQ3Opens())) return Quarter.Q3;
        if (!today.isBefore(cycle.getQ2Opens())) return Quarter.Q2;
        if (!today.isBefore(cycle.getQ1Opens())) return Quarter.Q1;
        return null;
    }

    private LocalDate quarterOpen(Cycle cycle, Quarter quarter) {
        return switch (quarter) {
            case Q1 -> cycle.getQ1Opens();
            case Q2 -> cycle.getQ2Opens();
            case Q3 -> cycle.getQ3Opens();
            case Q4 -> cycle.getQ4Opens();
        };
    }

    public record ScanResult(int created, int updated) {}
    private record Outcome(boolean created, boolean updated) {}

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }
}
