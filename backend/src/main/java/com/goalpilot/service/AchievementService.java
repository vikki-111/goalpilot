package com.goalpilot.service;

import com.goalpilot.domain.*;
import com.goalpilot.repo.*;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.AchievementDto;
import com.goalpilot.web.dto.Dtos.CheckinCommentDto;
import com.goalpilot.web.dto.Requests.AchievementRequest;
import com.goalpilot.web.dto.Requests.CommentRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AchievementService {

    private final AchievementRepository achievements;
    private final GoalRepository goals;
    private final CheckinCommentRepository comments;
    private final CycleRepository cycles;
    private final ProfileRepository profiles;
    private final SecurityService security;

    public AchievementService(AchievementRepository achievements, GoalRepository goals,
                              CheckinCommentRepository comments, CycleRepository cycles,
                              ProfileRepository profiles, SecurityService security) {
        this.achievements = achievements;
        this.goals = goals;
        this.comments = comments;
        this.cycles = cycles;
        this.profiles = profiles;
        this.security = security;
    }

    @Transactional(readOnly = true)
    public List<AchievementDto> forEmployeeQuarter(CurrentUser actor, UUID employeeId, Quarter quarter, UUID cycleId) {
        Profile employee = profiles.findById(employeeId).orElseThrow(() -> NotFound.of("Employee"));
        security.assertCanAccessEmployee(actor, employee);
        return achievements.findForEmployeeQuarter(employeeId, quarter, cycleId).stream()
                .map(AchievementDto::of).toList();
    }

    @Transactional
    public AchievementDto upsert(CurrentUser actor, UUID goalId, Quarter quarter, UUID cycleId,
                                 AchievementRequest body) {
        Goal goal = goals.findByIdWithSheetAndEmployee(goalId).orElseThrow(() -> NotFound.of("Goal"));
        GoalSheet sheet = goal.getSheet();
        boolean isOwner = sheet.getEmployee().getId().equals(actor.id());
        if (!isOwner && !security.isAdmin(actor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee can update their achievement");
        }
        if (sheet.getLockedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Goals must be approved before check-ins");
        }
        Cycle cycle = cycles.findById(cycleId).orElseThrow(() -> NotFound.of("Cycle"));

        Achievement achievement = achievements.findByGoalIdAndQuarterAndCycleId(goalId, quarter, cycleId)
                .orElseGet(() -> Achievement.create(goal, quarter, cycle));

        achievement.setActualValue(body.actualValue());
        achievement.setActualDate(body.actualDate());
        if (body.status() != null) {
            achievement.setStatus(body.status());
        }
        achievement.setScore(body.score());
        achievement.setEmployeeNote(body.employeeNote());
        achievement.setSubmittedAt(Instant.now());

        Achievement saved = achievements.save(achievement);
        syncSharedGoal(goal, saved);
        return AchievementDto.of(saved);
    }

    /** Shared-goal propagation (the one trigger that genuinely existed in the old schema). */
    private void syncSharedGoal(Goal goal, Achievement source) {
        List<UUID> siblingGoalIds = goals.findBySheetIdOrderBySortOrder(goal.getSheet().getId()).stream()
                .filter(g -> g.getSharedParent() != null
                        && goal.getSharedParent() != null
                        && g.getSharedParent().getId().equals(goal.getSharedParent().getId()))
                .map(Goal::getId)
                .filter(id -> !id.equals(goal.getId()))
                .toList();
        if (siblingGoalIds.isEmpty()) return;
        achievements.findByGoalIdIn(siblingGoalIds).stream()
                .filter(a -> a.getQuarter() == source.getQuarter()
                        && a.getCycle() != null && source.getCycle() != null
                        && a.getCycle().getId().equals(source.getCycle().getId()))
                .forEach(a -> {
                    a.setActualValue(source.getActualValue());
                    a.setActualDate(source.getActualDate());
                    a.setStatus(source.getStatus());
                    a.setScore(source.getScore());
                    a.setSubmittedAt(Instant.now());
                    achievements.save(a);
                });
    }

    @Transactional(readOnly = true)
    public List<CheckinCommentDto> comments(CurrentUser actor, UUID achievementId) {
        Achievement achievement = achievements.findById(achievementId).orElseThrow(() -> NotFound.of("Achievement"));
        security.assertCanAccessEmployee(actor, achievement.getGoal().getSheet().getEmployee());
        return comments.findByAchievementIdOrderByCreatedAt(achievementId).stream()
                .map(CheckinCommentDto::of).toList();
    }

    @Transactional
    public CheckinCommentDto addComment(CurrentUser actor, UUID achievementId, String text) {
        security.assertManagerOrAdmin(actor);
        Achievement achievement = achievements.findById(achievementId).orElseThrow(() -> NotFound.of("Achievement"));
        security.assertCanAccessEmployee(actor, achievement.getGoal().getSheet().getEmployee());
        Profile manager = profiles.findById(actor.id()).orElseThrow(() -> NotFound.of("Profile"));
        return CheckinCommentDto.of(comments.save(new CheckinComment(achievement, manager, text)));
    }
}
