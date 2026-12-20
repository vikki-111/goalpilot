package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.AuditService;
import com.goalpilot.web.dto.Dtos.AuditLogDto;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-log")
public class AuditController {

    private final AuditService audit;
    private final SecurityService security;

    public AuditController(AuditService audit, SecurityService security) {
        this.audit = audit;
        this.security = security;
    }

    /** Read-only by design: there is no insert/update/delete endpoint for the audit log. */
    @GetMapping
    public List<AuditLogDto> recent() {
        return audit.recent(security.requireUser());
    }
}
