package com.goalpilot.web;

import com.goalpilot.domain.Quarter;
import com.goalpilot.security.SecurityService;
import com.goalpilot.service.AchievementService;
import com.goalpilot.web.dto.Dtos.AchievementDto;
import com.goalpilot.web.dto.Dtos.CheckinCommentDto;
import com.goalpilot.web.dto.Requests.AchievementRequest;
import com.goalpilot.web.dto.Requests.CommentRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AchievementController {

    private final AchievementService achievements;
    private final SecurityService security;

    public AchievementController(AchievementService achievements, SecurityService security) {
        this.achievements = achievements;
        this.security = security;
    }

    @GetMapping("/achievements")
    public List<AchievementDto> forEmployee(@RequestParam UUID employeeId,
                                            @RequestParam Quarter quarter,
                                            @RequestParam UUID cycleId) {
        return achievements.forEmployeeQuarter(security.requireUser(), employeeId, quarter, cycleId);
    }

    @PutMapping("/achievements/goal/{goalId}")
    public AchievementDto upsert(@PathVariable UUID goalId,
                                 @RequestParam Quarter quarter,
                                 @RequestParam UUID cycleId,
                                 @Valid @RequestBody AchievementRequest body) {
        return achievements.upsert(security.requireUser(), goalId, quarter, cycleId, body);
    }

    @GetMapping("/achievements/{id}/comments")
    public List<CheckinCommentDto> comments(@PathVariable UUID id) {
        return achievements.comments(security.requireUser(), id);
    }

    @PostMapping("/achievements/{id}/comments")
    public CheckinCommentDto addComment(@PathVariable UUID id, @Valid @RequestBody CommentRequest body) {
        return achievements.addComment(security.requireUser(), id, body.comment());
    }
}
