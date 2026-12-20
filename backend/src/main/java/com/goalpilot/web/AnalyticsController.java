package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.AnalyticsService;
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
    public Object qoq() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.qoq();
    }

    @GetMapping("/heatmap")
    public Object heatmap() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.heatmap();
    }

    @GetMapping("/distribution")
    public Object distribution() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.distribution();
    }

    @GetMapping("/manager-effectiveness")
    public Object managerEffectiveness() {
        security.assertManagerOrAdmin(security.requireUser());
        return analytics.managerEffectiveness();
    }
}
