package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.web.dto.Dtos.*;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private final AchievementRepository achievements;
    private final GoalRepository goals;
    private final GoalSheetRepository sheets;
    private final ProfileRepository profiles;
    private final CycleRepository cycles;

    public AnalyticsService(AchievementRepository achievements, GoalRepository goals,
                            GoalSheetRepository sheets, ProfileRepository profiles,
                            CycleRepository cycles) {
        this.achievements = achievements;
        this.goals = goals;
        this.sheets = sheets;
        this.profiles = profiles;
        this.cycles = cycles;
    }

    /** Average score per department per quarter. */
    @Transactional(readOnly = true)
    public List<QoQPoint> qoq() {
        Map<String, Map<Quarter, List<BigDecimal>>> byDept = new LinkedHashMap<>();
        for (Achievement a : achievements.findAllForCycle(activeCycleId())) {
            String dept = departmentOf(a.getGoal().getSheet().getEmployee());
            byDept.computeIfAbsent(dept, d -> new EnumMap<>(Quarter.class))
                    .computeIfAbsent(a.getQuarter(), q -> new ArrayList<>())
                    .add(a.getScore());
        }
        List<QoQPoint> points = new ArrayList<>();
        for (Quarter q : Quarter.values()) {
            Map<String, Integer> row = new LinkedHashMap<>();
            byDept.forEach((dept, quarters) -> row.put(dept, average(quarters.get(q))));
            points.add(new QoQPoint(q.name(), row));
        }
        return points;
    }

    /** Scores grouped per entity and quarter; the shared shape behind qoq and heatmap. */
    private <K> Map<K, Map<Quarter, List<BigDecimal>>> groupByQuarter(
            List<Achievement> rows, java.util.function.Function<Achievement, K> key) {
        Map<K, Map<Quarter, List<BigDecimal>>> grouped = new LinkedHashMap<>();
        for (Achievement a : rows) {
            grouped.computeIfAbsent(key.apply(a), k -> new EnumMap<>(Quarter.class))
                    .computeIfAbsent(a.getQuarter(), q -> new ArrayList<>())
                    .add(a.getScore());
        }
        return grouped;
    }

    /** Per-employee average by quarter - rendered as an HTML table on the client. */
    @Transactional(readOnly = true)
    public List<HeatmapRow> heatmap() {
        List<Achievement> rows = achievements.findAllForCycle(activeCycleId());
        Map<UUID, Profile> people = new HashMap<>();
        for (Achievement a : rows) {
            Profile employee = a.getGoal().getSheet().getEmployee();
            people.put(employee.getId(), employee);
        }
        Map<UUID, Map<Quarter, List<BigDecimal>>> byEmployee =
                groupByQuarter(rows, a -> a.getGoal().getSheet().getEmployee().getId());
        return byEmployee.entrySet().stream()
                .map(e -> {
                    Profile p = people.get(e.getKey());
                    return new HeatmapRow(p.getFullName(), departmentOf(p),
                            average(e.getValue().get(Quarter.Q1)),
                            average(e.getValue().get(Quarter.Q2)),
                            average(e.getValue().get(Quarter.Q3)),
                            average(e.getValue().get(Quarter.Q4)));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Distribution distribution() {
        Map<String, Integer> byThrust = new LinkedHashMap<>();
        Map<String, Integer> byUom = new LinkedHashMap<>();
        for (Goal g : goals.findAllForCycle(activeCycleId())) {
            String thrust = g.getThrustArea() == null ? "Unassigned" : g.getThrustArea().getName();
            byThrust.merge(thrust, 1, Integer::sum);
            byUom.merge(g.getUomType().name(), 1, Integer::sum);
        }
        return new Distribution(
                byThrust.entrySet().stream().map(e -> new NamedCount(e.getKey(), e.getValue())).toArray(NamedCount[]::new),
                byUom.entrySet().stream().map(e -> new NamedCount(e.getKey(), e.getValue())).toArray(NamedCount[]::new));
    }

    @Transactional(readOnly = true)
    public List<ManagerEffectiveness> managerEffectiveness() {
        List<ManagerEffectiveness> result = new ArrayList<>();
        for (Profile manager : profiles.findByRole(UserRole.manager)) {
            List<UUID> reportIds = profiles.findByManagerId(manager.getId()).stream().map(Profile::getId).toList();
            if (reportIds.isEmpty()) continue;
            List<UUID> sheetIds = sheets.findByEmployeeIdInAndStatusIn(reportIds,
                            List.of(GoalStatus.approved)).stream()
                    .map(GoalSheet::getId).toList();
            if (sheetIds.isEmpty()) {
                result.add(new ManagerEffectiveness(manager.getFullName(), 0, 0, 0));
                continue;
            }
            List<UUID> goalIds = goals.findBySheetIdInOrderBySortOrder(sheetIds).stream()
                    .map(Goal::getId).toList();
            List<Achievement> results = goalIds.isEmpty() ? List.of() : achievements.findByGoalIdIn(goalIds);
            int completed = (int) results.stream().filter(a -> a.getStatus() == CheckinStatus.completed).count();
            int total = results.size();
            result.add(new ManagerEffectiveness(manager.getFullName(),
                    total == 0 ? 0 : Math.round(completed * 100f / total), completed, total));
        }
        return result;
    }

    private UUID activeCycleId() {
        return cycles.findFirstByActiveTrueOrderByCreatedAtDesc()
                .orElseThrow(() -> new IllegalStateException("No active cycle")).getId();
    }

    private String departmentOf(Profile p) {
        return p.getDepartment() == null ? "Unknown" : p.getDepartment();
    }

    private Integer average(List<BigDecimal> scores) {
        if (scores == null) return null;
        List<BigDecimal> present = scores.stream().filter(Objects::nonNull).toList();
        if (present.isEmpty()) return null;
        BigDecimal sum = present.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(present.size()), 0, java.math.RoundingMode.HALF_UP).intValue();
    }
}
