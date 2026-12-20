package com.goalpilot.repo;

import com.goalpilot.domain.Cycle;
import com.goalpilot.domain.ThrustArea;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ThrustAreaRepository extends JpaRepository<ThrustArea, UUID> {
    List<ThrustArea> findByCycleIdOrderByName(UUID cycleId);
    List<ThrustArea> findAllByOrderByName();
    List<ThrustArea> findByCycle(Cycle cycle);
}
