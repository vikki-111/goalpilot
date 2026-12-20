package com.goalpilot.service;

import com.goalpilot.domain.Cycle;
import com.goalpilot.repo.CycleRepository;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.CycleDto;
import com.goalpilot.web.dto.Requests.CycleRequest;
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

    @Transactional
    public CycleDto create(CurrentUser actor, CycleRequest body) {
        security.assertAdmin(actor);
        Cycle cycle = new Cycle();
        apply(cycle, body);
        if (Boolean.TRUE.equals(body.isActive())) {
            cycles.deactivateAll();
        }
        return CycleDto.of(cycles.save(cycle));
    }

    @Transactional
    public CycleDto update(CurrentUser actor, UUID cycleId, CycleRequest body) {
        security.assertAdmin(actor);
        Cycle cycle = cycles.findById(cycleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cycle not found"));
        apply(cycle, body);
        if (Boolean.TRUE.equals(body.isActive())) {
            cycles.activateExclusively(cycleId);
        }
        return CycleDto.of(cycles.save(cycle));
    }

    @Transactional
    public void delete(CurrentUser actor, UUID cycleId) {
        security.assertAdmin(actor);
        cycles.deleteById(cycleId);
    }

    private void apply(Cycle cycle, CycleRequest body) {
        if (body.label() != null) cycle.setLabel(body.label());
        if (body.year() != null) cycle.setYear(body.year());
        if (body.goalSettingOpens() != null) cycle.setGoalSettingOpens(body.goalSettingOpens());
        if (body.q1Opens() != null) cycle.setQ1Opens(body.q1Opens());
        if (body.q2Opens() != null) cycle.setQ2Opens(body.q2Opens());
        if (body.q3Opens() != null) cycle.setQ3Opens(body.q3Opens());
        if (body.q4Opens() != null) cycle.setQ4Opens(body.q4Opens());
        if (body.isActive() != null) cycle.setActive(body.isActive());
    }
}
