package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.AnalyticsService;
import com.goalpilot.web.dto.Dtos;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analytics;
    private final SecurityService security;

    public AnalyticsController(AnalyticsService analytics, SecurityService security) {
        this.analytics = analytics;
        this.security = security;
    }

    @GetMapping("/qoq")
    public List<Dtos.QoQPoint> qoq() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.qoq();
    }

    @GetMapping("/heatmap")
    public List<Dtos.HeatmapRow> heatmap() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.heatmap();
    }

    @GetMapping("/distribution")
    public Dtos.Distribution distribution() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.distribution();
    }

    @GetMapping("/manager-effectiveness")
    public List<Dtos.ManagerEffectiveness> managerEffectiveness() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.managerEffectiveness();
    }
}
