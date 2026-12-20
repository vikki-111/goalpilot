package com.goalpilot.repo;

import com.goalpilot.domain.Cycle;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CycleRepository extends JpaRepository<Cycle, UUID> {
    Optional<Cycle> findFirstByActiveTrueOrderByCreatedAtDesc();
    List<Cycle> findAllByOrderByYearDesc();
}
