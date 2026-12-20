package com.goalpilot.service;

import com.goalpilot.domain.Cycle;
import com.goalpilot.repo.CycleRepository;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.CycleDto;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CycleService {

    private final CycleRepository cycles;
    private final SecurityService security;

    public CycleService(CycleRepository cycles, SecurityService security) {
        this.cycles = cycles;
        this.security = security;
    }

    @Transactional(readOnly = true)
    public CycleDto active() {
        return cycles.findFirstByActiveTrueOrderByCreatedAtDesc()
                .map(CycleDto::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No active cycle"));
    }

    @Transactional(readOnly = true)
    public List<CycleDto> list() {
        return cycles.findAllByOrderByYearDesc().stream().map(CycleDto::of).toList();
    }

    /** Exactly one cycle is active at a time. */
    @Transactional
    public CycleDto activate(CurrentUser actor, UUID cycleId) {
        security.assertAdmin(actor);
        Cycle target = cycles.findById(cycleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cycle not found"));
        cycles.findAll().forEach(c -> c.setActive(c.getId().equals(cycleId)));
        return CycleDto.of(cycles.save(target));
    }
}
