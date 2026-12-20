package com.goalpilot.service;

import com.goalpilot.repo.ThrustAreaRepository;
import com.goalpilot.web.dto.Dtos.ThrustAreaDto;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ThrustAreaService {

    private final ThrustAreaRepository thrustAreas;

    public ThrustAreaService(ThrustAreaRepository thrustAreas) {
        this.thrustAreas = thrustAreas;
    }

    @Transactional(readOnly = true)
    public List<ThrustAreaDto> list(UUID cycleId) {
        var areas = cycleId == null
                ? thrustAreas.findAllByOrderByName()
                : thrustAreas.findByCycleIdOrderByName(cycleId);
        return areas.stream().map(ThrustAreaDto::of).toList();
    }
}
