package com.goalpilot.repo;

import com.goalpilot.domain.Cycle;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CycleRepository extends JpaRepository<Cycle, UUID> {
    Optional<Cycle> findFirstByActiveTrueOrderByCreatedAtDesc();
    List<Cycle> findAllByOrderByYearDesc();

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("update Cycle c set c.active = false")
    int deactivateAll();

    /** Exactly one active cycle, expressed as two statements instead of loading the table. */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "update Cycle c set c.active = (c.id = :cycleId)")
    int activateExclusively(@org.springframework.data.repository.query.Param("cycleId") UUID cycleId);
}
