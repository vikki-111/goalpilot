package com.goalpilot.web;

import com.goalpilot.domain.Quarter;
import com.goalpilot.security.SecurityService;
import com.goalpilot.service.DashboardService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboard;
    private final SecurityService security;

    public DashboardController(DashboardService dashboard, SecurityService security) {
        this.dashboard = dashboard;
        this.security = security;
    }

    @GetMapping("/org-stats")
    public DashboardService.OrgStats orgStats(@RequestParam UUID cycleId) {
        return dashboard.orgStats(security.requireUser(), cycleId);
    }

    @GetMapping("/checkin-completion")
    public DashboardService.CheckinCompletion checkinCompletion(@RequestParam UUID cycleId,
                                                                @RequestParam Quarter quarter) {
        return dashboard.checkinCompletion(security.requireUser(), cycleId, quarter);
    }

    @GetMapping("/team-sheets")
    public List<DashboardService.TeamSheet> teamSheets(@RequestParam UUID cycleId) {
        return dashboard.teamSheets(security.requireUser(), cycleId);
    }

    @GetMapping("/team-summary")
    public List<DashboardService.TeamSummary> teamSummary(@RequestParam UUID cycleId,
                                                         @RequestParam Quarter quarter) {
        return dashboard.teamSummary(security.requireUser(), cycleId, quarter);
    }

    @GetMapping("/departments")
    public List<DashboardService.DepartmentSummary> departments(@RequestParam UUID cycleId,
                                                               @RequestParam Quarter quarter) {
        return dashboard.departments(security.requireUser(), cycleId, quarter);
    }

    /** Goals plus their achievements for one employee/quarter (manager check-in view). */
    @GetMapping("/checkin-detail")
    public DashboardService.CheckinDetail checkinDetail(@RequestParam UUID employeeId,
                                                        @RequestParam UUID cycleId,
                                                        @RequestParam Quarter quarter) {
        return dashboard.checkinDetail(security.requireUser(), employeeId, cycleId, quarter);
    }
}
