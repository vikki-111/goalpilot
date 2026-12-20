package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.EscalationService;
import com.goalpilot.web.dto.Dtos.EscalationLogDto;
import com.goalpilot.web.dto.Dtos.EscalationRuleDto;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/escalation")
public class EscalationController {

    private final EscalationService escalation;
    private final SecurityService security;

    public EscalationController(EscalationService escalation, SecurityService security) {
        this.escalation = escalation;
        this.security = security;
    }

    @GetMapping("/rules")
    public List<EscalationRuleDto> rules() {
        return escalation.listRules();
    }

    @PatchMapping("/rules/{id}")
    public EscalationRuleDto updateRule(@PathVariable UUID id, @RequestBody Map<String, Object> body) {
        Integer threshold = body.get("thresholdDays") == null ? null
                : Integer.valueOf(String.valueOf(body.get("thresholdDays")));
        Boolean active = body.get("isActive") == null ? null : Boolean.valueOf(String.valueOf(body.get("isActive")));
        return escalation.updateRule(security.requireUser(), id, threshold, active);
    }

    @GetMapping("/log")
    public List<EscalationLogDto> log() {
        return escalation.log(security.requireUser());
    }

    @PostMapping("/log/{id}/resolve")
    public void resolve(@PathVariable UUID id) {
        escalation.resolve(security.requireUser(), id);
    }

    @PostMapping("/scan")
    public EscalationService.ScanResult scan() {
        return escalation.scan(security.requireUser());
    }
}
