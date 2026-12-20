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

    @Transactional(readOnly = true)
    public List<ReportRow> rows(CurrentUser actor, UUID cycleId, boolean includeEmptyQuarters) {
        security.assertAdmin(actor);

        List<GoalSheet> approvedSheets = sheets.findByCycleIdWithEmployee(cycleId).stream()
                .filter(s -> s.getStatus() == GoalStatus.approved || s.getStatus() == GoalStatus.locked)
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
