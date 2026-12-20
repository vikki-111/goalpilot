package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Row-level reporting. Both admin report views used to issue one query per goal from
 * the browser; this builds the flat row set once, server-side.
 */
@Service
public class ReportService {

    private final GoalRepository goals;
    private final GoalSheetRepository sheets;
    private final AchievementRepository achievements;
    private final ProfileRepository profiles;
    private final SecurityService security;

    public ReportService(GoalRepository goals, GoalSheetRepository sheets,
                         AchievementRepository achievements, ProfileRepository profiles,
                         SecurityService security) {
        this.goals = goals;
        this.sheets = sheets;
        this.achievements = achievements;
        this.profiles = profiles;
        this.security = security;
    }

    public record ReportRow(String employee, String department, String manager, String goalTitle,
                            String thrustArea, String uomType, String target, String quarter,
                            String actual, BigDecimal score, String status) {}

    /** Pivoted per-goal row: one row with q1..q4 columns (the Reports table shape). */
    public record GoalReportRow(String employee, String department, String goalTitle,
                                String thrustArea, String uomType, String target,
                                String q1Actual, String q2Actual, String q3Actual, String q4Actual,
                                BigDecimal q1Score, BigDecimal q2Score, BigDecimal q3Score,
                                BigDecimal q4Score) {}

    @Transactional(readOnly = true)
    public List<GoalReportRow> goalRows(CurrentUser actor, UUID cycleId) {
        Map<String, GoalReportRow> byGoal = new LinkedHashMap<>();
        for (ReportRow row : rows(actor, cycleId, false)) {
            String key = row.employee() + "|" + row.goalTitle();
            GoalReportRow target = byGoal.get(key);
            if (target == null) {
                target = new GoalReportRow(row.employee(), row.department(), row.goalTitle(),
                        row.thrustArea(), row.uomType(), row.target(), "—", "—", "—", "—",
                        null, null, null, null);
                byGoal.put(key, target);
            }
            byGoal.put(key, switch (row.quarter()) {
                case "Q1" -> withQuarter(target, row, 1);
                case "Q2" -> withQuarter(target, row, 2);
                case "Q3" -> withQuarter(target, row, 3);
                case "Q4" -> withQuarter(target, row, 4);
                default -> target;
            });
        }
        return new ArrayList<>(byGoal.values());
    }

    private GoalReportRow withQuarter(GoalReportRow r, ReportRow q, int quarter) {
        return new GoalReportRow(r.employee(), r.department(), r.goalTitle(), r.thrustArea(),
                r.uomType(), r.target(),
                quarter == 1 ? q.actual() : r.q1Actual(),
                quarter == 2 ? q.actual() : r.q2Actual(),
                quarter == 3 ? q.actual() : r.q3Actual(),
                quarter == 4 ? q.actual() : r.q4Actual(),
                quarter == 1 ? q.score() : r.q1Score(),
                quarter == 2 ? q.score() : r.q2Score(),
                quarter == 3 ? q.score() : r.q3Score(),
                quarter == 4 ? q.score() : r.q4Score());
    }

    @Transactional(readOnly = true)
    public List<ReportRow> rows(CurrentUser actor, UUID cycleId, boolean includeEmptyQuarters) {
        security.assertAdmin(actor);

        List<GoalSheet> approvedSheets = sheets.findByCycleIdWithEmployee(cycleId).stream()
                .filter(s -> s.getStatus() == GoalStatus.approved)
                .toList();
        if (approvedSheets.isEmpty()) return List.of();

        List<Goal> cycleGoals = goals.findBySheetIdInOrderBySortOrder(
                approvedSheets.stream().map(GoalSheet::getId).toList());
        if (cycleGoals.isEmpty()) return List.of();

        Map<UUID, List<Achievement>> byGoal = new HashMap<>();
        for (Achievement a : achievements.findByGoalIdIn(cycleGoals.stream().map(Goal::getId).toList())) {
            byGoal.computeIfAbsent(a.getGoal().getId(), k -> new ArrayList<>()).add(a);
        }

        List<ReportRow> rows = new ArrayList<>();
        for (Goal goal : cycleGoals) {
            Profile employee = goal.getSheet().getEmployee();
            String managerName = employee.getManager() == null ? "—" : employee.getManager().getFullName();
            String target = targetDisplay(goal);
            List<Achievement> found = byGoal.getOrDefault(goal.getId(), List.of()).stream()
                    .filter(a -> a.getCycle() != null && a.getCycle().getId().equals(cycleId))
                    .toList();

            if (found.isEmpty() && includeEmptyQuarters) {
                for (Quarter quarter : Quarter.values()) {
                    rows.add(new ReportRow(employee.getFullName(), orDash(employee.getDepartment()),
                            managerName, goal.getTitle(), thrustName(goal), goal.getUomType().name(),
                            target, quarter.name(), "—", null, "not_started"));
                }
                continue;
            }
            for (Achievement a : found) {
                String actual = goal.getUomType() == UomType.timeline
                        ? (a.getActualDate() == null ? "—" : a.getActualDate().toString())
                        : (a.getActualValue() == null ? "—" : a.getActualValue().toPlainString());
                rows.add(new ReportRow(employee.getFullName(), orDash(employee.getDepartment()),
                        managerName, goal.getTitle(), thrustName(goal), goal.getUomType().name(),
                        target, a.getQuarter().name(), actual, a.getScore(),
                        a.getStatus() == null ? "not_started" : a.getStatus().name()));
            }
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public List<String> departments(CurrentUser actor) {
        security.assertAdmin(actor);
        return profiles.findByRole(UserRole.employee).stream()
                .map(Profile::getDepartment)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
    }

    private static String targetDisplay(Goal goal) {
        return switch (goal.getUomType()) {
            case timeline -> goal.getTargetDate() == null ? "—" : goal.getTargetDate().toString();
            case zero -> "0";
            default -> goal.getTargetValue() == null ? "—" : goal.getTargetValue().toPlainString();
        };
    }

    private static String thrustName(Goal goal) {
        return goal.getThrustArea() == null ? "—" : goal.getThrustArea().getName();
    }

    private static String orDash(String value) {
        return value == null ? "—" : value;
    }
}
