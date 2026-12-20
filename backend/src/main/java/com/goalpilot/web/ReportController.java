package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.ReportService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reports;
    private final SecurityService security;

    public ReportController(ReportService reports, SecurityService security) {
        this.reports = reports;
        this.security = security;
    }

    @GetMapping("/rows")
    public List<ReportService.GoalReportRow> rows(@RequestParam UUID cycleId) {
        return reports.goalRows(security.requireUser(), cycleId);
    }

    /** Same data with a placeholder row per quarter for goals that have no check-in yet. */
    @GetMapping("/checkin-rows")
    public List<ReportService.ReportRow> checkinRows(@RequestParam UUID cycleId) {
        return reports.rows(security.requireUser(), cycleId, true);
    }

    @GetMapping("/departments")
    public List<String> departments() {
        return reports.departments(security.requireUser());
    }
}
