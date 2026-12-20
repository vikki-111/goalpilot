package com.goalpilot.web;

import com.goalpilot.security.SecurityService;
import com.goalpilot.service.CycleService;
import com.goalpilot.service.ThrustAreaService;
import com.goalpilot.web.dto.Dtos.CycleDto;
import com.goalpilot.web.dto.Requests.CycleRequest;
import com.goalpilot.web.dto.Dtos.ThrustAreaDto;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CycleController {

    private final CycleService cycles;
    private final ThrustAreaService thrustAreas;
    private final SecurityService security;

    public CycleController(CycleService cycles, ThrustAreaService thrustAreas, SecurityService security) {
        this.cycles = cycles;
        this.thrustAreas = thrustAreas;
        this.security = security;
    }

    @GetMapping("/cycles/active")
    public CycleDto active() {
        return cycles.active();
    }

    @GetMapping("/cycles")
    public List<CycleDto> list() {
        return cycles.list();
    }

    @PostMapping("/cycles/{id}/activate")
    public CycleDto activate(@PathVariable UUID id) {
        return cycles.activate(security.requireUser(), id);
    }

    @PostMapping("/cycles")
    public CycleDto create(@RequestBody CycleRequest body) {
        return cycles.create(security.requireUser(), body);
    }

    @PatchMapping("/cycles/{id}")
    public CycleDto update(@PathVariable UUID id, @RequestBody CycleRequest body) {
        return cycles.update(security.requireUser(), id, body);
    }

    @DeleteMapping("/cycles/{id}")
    public void delete(@PathVariable UUID id) {
        cycles.delete(security.requireUser(), id);
    }

    @GetMapping("/thrust-areas")
    public List<ThrustAreaDto> thrustAreas(@RequestParam(required = false) UUID cycleId) {
        return thrustAreas.list(cycleId);
    }
}
