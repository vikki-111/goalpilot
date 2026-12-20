package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dashboard aggregates. These used to be 3-6 sequential Supabase queries per widget in
 * the browser; they are computed once on the server instead.
 */
@Service
public class DashboardService {

    private final ProfileRepository profiles;
    private final GoalSheetRepository sheets;
    private final GoalRepository goals;
    private final AchievementRepository achievements;
    private final SecurityService security;

    public DashboardService(ProfileRepository profiles, GoalSheetRepository sheets,
                            GoalRepository goals, AchievementRepository achievements,
                            SecurityService security) {
        this.profiles = profiles;
        this.sheets = sheets;
        this.goals = goals;
        this.achievements = achievements;
        this.security = security;
    }

    public record OrgStats(int totalEmployees, int goalsSubmitted, int goalsApproved, int goalsPending) {}

    public record CheckinCompletion(String quarter, int submittedCount, int totalEmployees, int completionPct) {}

    public record TeamSheet(UUID id, UUID employeeId, String employeeName, String department, String email,
                            UUID cycleId, String status, String submittedAt, String approvedAt,
                            String managerComment, String lockedAt, int goalCount, int totalWeightage) {}

    public record TeamSummary(UUID employeeId, String fullName, String department, String quarter,
                              int achievementsSubmitted, int totalGoals, Integer avgScore) {}

    public record DepartmentSummary(String department, int employeeCount, Integer avgScore, int checkinPct) {}

    /** One employee's goals with the achievement for the requested quarter attached. */
    public record CheckinGoal(UUID id, String title, String uomType, String targetValue, String targetDate,
                              int weightage, AchievementView achievement) {}

    public record AchievementView(UUID id, UUID goalId, String quarter, String status, BigDecimal score,
                                  BigDecimal actualValue, String actualDate) {}

    public record CheckinDetail(UUID employeeId, String employeeName, String department, UUID sheetId,
                                String sheetStatus, List<CheckinGoal> goals) {}

    @Transactional(readOnly = true)
    public OrgStats orgStats(CurrentUser actor, UUID cycleId) {
        security.assertAdmin(actor);
        List<Profile> employees = profiles.findByRole(UserRole.employee);
        List<GoalSheet> cycleSheets = sheets.findByCycleIdWithEmployee(cycleId);
        int submitted = (int) cycleSheets.stream().filter(s -> s.getStatus() == GoalStatus.submitted).count();
        int approved = (int) cycleSheets.stream()
                .filter(s -> s.getStatus() == GoalStatus.approved).count();
        int pending = (int) cycleSheets.stream()
                .filter(s -> s.getStatus() == GoalStatus.draft || s.getStatus() == GoalStatus.returned).count();
        return new OrgStats(employees.size(), submitted, approved, pending);
    }

    @Transactional(readOnly = true)
    public CheckinCompletion checkinCompletion(CurrentUser actor, UUID cycleId, Quarter quarter) {
        security.assertManagerOrAdmin(actor);
        List<UUID> employeeIds = visibleEmployeeIds(actor);
        if (employeeIds.isEmpty()) return new CheckinCompletion(quarter.name(), 0, 0, 0);

        int submitted = achievements.findEmployeesWithSubmitted(employeeIds, quarter, cycleId).size();
        int pct = Math.round(submitted * 100f / employeeIds.size());
        return new CheckinCompletion(quarter.name(), submitted, employeeIds.size(), pct);
    }

    @Transactional(readOnly = true)
    public List<TeamSheet> teamSheets(CurrentUser actor, UUID cycleId) {
        security.assertManagerOrAdmin(actor);
        List<UUID> employeeIds = visibleEmployeeIds(actor);
        if (employeeIds.isEmpty()) return List.of();

        List<GoalSheet> cycleSheets = sheets.findByEmployeeIdInAndStatusIn(employeeIds,
                List.of(GoalStatus.draft, GoalStatus.submitted, GoalStatus.approved,
                        GoalStatus.returned)).stream()
                .filter(sheet -> sheet.getCycle().getId().equals(cycleId))
                .toList();
        if (cycleSheets.isEmpty()) return List.of();

        // One grouped query for all sheets instead of one goals query per sheet.
        Map<UUID, int[]> perSheet = new HashMap<>();
        for (Object[] row : goals.summarizeBySheetIds(
                cycleSheets.stream().map(GoalSheet::getId).toList())) {
            perSheet.put((UUID) row[0],
                    new int[]{((Number) row[1]).intValue(), ((Number) row[2]).intValue()});
        }

        List<TeamSheet> result = new ArrayList<>();
        for (GoalSheet sheet : cycleSheets) {
            int[] summary = perSheet.getOrDefault(sheet.getId(), new int[]{0, 0});
            result.add(new TeamSheet(sheet.getId(), sheet.getEmployee().getId(),
                    sheet.getEmployee().getFullName(), sheet.getEmployee().getDepartment(),
                    sheet.getEmployee().getEmail(), sheet.getCycle().getId(), sheet.getStatus().name(),
                    instant(sheet.getSubmittedAt()), instant(sheet.getApprovedAt()),
                    sheet.getManagerComment(), instant(sheet.getLockedAt()),
                    summary[0], summary[1]));
        }
        result.sort(Comparator.comparing(TeamSheet::submittedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    @Transactional(readOnly = true)
    public List<TeamSummary> teamSummary(CurrentUser actor, UUID cycleId, Quarter quarter) {
        security.assertManagerOrAdmin(actor);
        Set<UUID> visible = Set.copyOf(visibleEmployeeIds(actor));
        if (visible.isEmpty()) return List.of();

        // Two queries total: all cycle goals, and all cycle achievements for those goals.
        List<Goal> cycleGoals = goals.findAllForCycle(cycleId).stream()
                .filter(g -> visible.contains(g.getSheet().getEmployee().getId()))
                .toList();
        Map<UUID, Integer> goalCounts = new HashMap<>();
        for (Goal g : cycleGoals) {
            goalCounts.merge(g.getSheet().getEmployee().getId(), 1, Integer::sum);
        }
        Map<UUID, List<Achievement>> byEmployee = achievements.findAllForCycle(cycleId).stream()
                .filter(a -> a.getQuarter() == quarter)
                .collect(java.util.stream.Collectors.groupingBy(
                        a -> a.getGoal().getSheet().getEmployee().getId()));

        List<TeamSummary> result = new ArrayList<>();
        for (Profile employee : profiles.findAllById(visible)) {
            Integer goalCount = goalCounts.get(employee.getId());
            if (goalCount == null) continue;
            List<Achievement> found = byEmployee.getOrDefault(employee.getId(), List.of());
            int submitted = (int) found.stream().filter(a -> a.getSubmittedAt() != null).count();
            result.add(new TeamSummary(employee.getId(), employee.getFullName(), employee.getDepartment(),
                    quarter.name(), submitted, goalCount, averageScore(found)));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DepartmentSummary> departments(CurrentUser actor, UUID cycleId, Quarter quarter) {
        security.assertAdmin(actor);
        Map<String, List<Profile>> byDept = new LinkedHashMap<>();
        for (Profile employee : profiles.findByRole(UserRole.employee)) {
            byDept.computeIfAbsent(employee.getDepartment() == null ? "Unassigned" : employee.getDepartment(),
                    d -> new ArrayList<>()).add(employee);
        }

        // One achievements query for the whole cycle, grouped in memory by department.
        List<Achievement> cycleAchievements = achievements.findAllForCycle(cycleId).stream()
                .filter(a -> a.getQuarter() == quarter)
                .toList();

        List<DepartmentSummary> result = new ArrayList<>();
        for (var entry : byDept.entrySet()) {
            Set<UUID> memberIds = entry.getValue().stream().map(Profile::getId)
                    .collect(java.util.stream.Collectors.toSet());
            List<Achievement> found = cycleAchievements.stream()
                    .filter(a -> memberIds.contains(a.getGoal().getSheet().getEmployee().getId()))
                    .toList();
            Set<UUID> submittedEmployees = found.stream()
                    .filter(a -> a.getSubmittedAt() != null)
                    .map(a -> a.getGoal().getSheet().getEmployee().getId())
                    .collect(java.util.stream.Collectors.toSet());
            int pct = entry.getValue().isEmpty() ? 0
                    : Math.round(submittedEmployees.size() * 100f / entry.getValue().size());
            result.add(new DepartmentSummary(entry.getKey(), entry.getValue().size(),
                    averageScore(found), pct));
        }
        return result;
    }

    /** One BigDecimal average instead of the per-method copies. */
    private static Integer averageScore(List<Achievement> rows) {
        List<BigDecimal> scores = rows.stream().map(Achievement::getScore).filter(Objects::nonNull).toList();
        return scores.isEmpty() ? null
                : scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(scores.size()), 0, RoundingMode.HALF_UP).intValue();
    }

    @Transactional(readOnly = true)
    public CheckinDetail checkinDetail(CurrentUser actor, UUID employeeId, UUID cycleId, Quarter quarter) {
        Profile employee = profiles.findById(employeeId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Employee not found"));
        security.assertCanAccessEmployee(actor, employee);

        GoalSheet sheet = sheets.findByEmployeeIdAndCycleId(employeeId, cycleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Goal sheet not found"));

        List<Goal> sheetGoals = goals.findBySheetIdOrderBySortOrder(sheet.getId());
        Map<UUID, Achievement> byGoal = new HashMap<>();
        if (!sheetGoals.isEmpty()) {
            for (Achievement a : achievements.findByGoalIdIn(sheetGoals.stream().map(Goal::getId).toList())) {
                if (a.getQuarter() == quarter && a.getCycle() != null
                        && a.getCycle().getId().equals(cycleId)) {
                    byGoal.put(a.getGoal().getId(), a);
                }
            }
        }

        List<CheckinGoal> rows = sheetGoals.stream().map(g -> {
            Achievement a = byGoal.get(g.getId());
            AchievementView view = a == null ? null : new AchievementView(a.getId(), g.getId(),
                    a.getQuarter().name(), a.getStatus() == null ? null : a.getStatus().name(),
                    a.getScore(), a.getActualValue(), a.getActualDate() == null ? null : a.getActualDate().toString());
            return new CheckinGoal(g.getId(), g.getTitle(),
                    g.getUomType() == null ? null : g.getUomType().name(),
                    g.getTargetValue() == null ? null : g.getTargetValue().toPlainString(),
                    g.getTargetDate() == null ? null : g.getTargetDate().toString(),
                    g.getWeightage() == null ? 0 : g.getWeightage().intValue(), view);
        }).toList();

        return new CheckinDetail(employee.getId(), employee.getFullName(), employee.getDepartment(),
                sheet.getId(), sheet.getStatus().name(), rows);
    }

    private List<Profile> visibleEmployees(CurrentUser actor) {
        if (security.isAdmin(actor)) return profiles.findByRole(UserRole.employee);
        return profiles.findByManagerId(actor.id());
    }

    private List<UUID> visibleEmployeeIds(CurrentUser actor) {
        return visibleEmployees(actor).stream().map(Profile::getId).toList();
    }

    private static String instant(java.time.Instant value) {
        return value == null ? null : value.toString();
    }
}
