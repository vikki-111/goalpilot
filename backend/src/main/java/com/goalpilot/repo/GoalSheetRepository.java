package com.goalpilot.repo;

import com.goalpilot.domain.GoalSheet;
import com.goalpilot.domain.GoalStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoalSheetRepository extends JpaRepository<GoalSheet, UUID> {

    Optional<GoalSheet> findByEmployeeIdAndCycleId(UUID employeeId, UUID cycleId);

    List<GoalSheet> findByEmployeeId(UUID employeeId);

    @Query("select s from GoalSheet s join fetch s.employee e join fetch e.manager where s.status in :statuses order by s.createdAt")
    List<GoalSheet> findByStatusInWithEmployee(@Param("statuses") Collection<GoalStatus> statuses);

    @Query("select s from GoalSheet s join fetch s.employee e where s.employee.id in :employeeIds and s.status in :statuses")
    List<GoalSheet> findByEmployeeIdInAndStatusIn(@Param("employeeIds") Collection<UUID> employeeIds,
                                                  @Param("statuses") Collection<GoalStatus> statuses);

    @Query("select s from GoalSheet s join fetch s.employee e join fetch s.cycle c where s.cycle.id = :cycleId")
    List<GoalSheet> findByCycleIdWithEmployee(@Param("cycleId") UUID cycleId);

    @Query("select s from GoalSheet s join fetch s.employee e join fetch e.manager where s.id = :id")
    Optional<GoalSheet> findByIdWithEmployee(@Param("id") UUID id);
}
