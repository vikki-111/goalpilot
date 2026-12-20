package com.goalpilot.service;

import com.goalpilot.domain.Cycle;
import com.goalpilot.repo.CycleRepository;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.CycleDto;
import java.util.List;
import java.util.Map;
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
    public CycleDto create(CurrentUser actor, Map<String, Object> body) {
        security.assertAdmin(actor);
        Cycle cycle = new Cycle();
        apply(cycle, body);
        if (Boolean.parseBoolean(String.valueOf(body.get("isActive")))) {
            cycles.findAll().forEach(c -> c.setActive(false));
        }
        return CycleDto.of(cycles.save(cycle));
    }

    @Transactional
    public CycleDto update(CurrentUser actor, UUID cycleId, Map<String, Object> body) {
        security.assertAdmin(actor);
        Cycle cycle = cycles.findById(cycleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cycle not found"));
        apply(cycle, body);
        if (Boolean.parseBoolean(String.valueOf(body.get("isActive")))) {
            cycles.findAll().forEach(c -> c.setActive(c.getId().equals(cycleId)));
        }
        return CycleDto.of(cycles.save(cycle));
    }

    @Transactional
    public void delete(CurrentUser actor, UUID cycleId) {
        security.assertAdmin(actor);
        cycles.deleteById(cycleId);
    }

    private void apply(Cycle cycle, Map<String, Object> body) {
        if (body.get("label") != null) cycle.setLabel(String.valueOf(body.get("label")));
        if (body.get("year") != null) cycle.setYear(Integer.parseInt(String.valueOf(body.get("year"))));
        if (body.get("goalSettingOpens") != null) {
            cycle.setGoalSettingOpens(java.time.LocalDate.parse(String.valueOf(body.get("goalSettingOpens"))));
        }
        if (body.get("q1Opens") != null) cycle.setQ1Opens(java.time.LocalDate.parse(String.valueOf(body.get("q1Opens"))));
        if (body.get("q2Opens") != null) cycle.setQ2Opens(java.time.LocalDate.parse(String.valueOf(body.get("q2Opens"))));
        if (body.get("q3Opens") != null) cycle.setQ3Opens(java.time.LocalDate.parse(String.valueOf(body.get("q3Opens"))));
        if (body.get("q4Opens") != null) cycle.setQ4Opens(java.time.LocalDate.parse(String.valueOf(body.get("q4Opens"))));
        if (body.get("isActive") != null) cycle.setActive(Boolean.parseBoolean(String.valueOf(body.get("isActive"))));
    }
}
