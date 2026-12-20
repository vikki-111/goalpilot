package com.goalpilot.repo;

import com.goalpilot.domain.EscalationLog;
import com.goalpilot.domain.Quarter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EscalationLogRepository extends JpaRepository<EscalationLog, UUID> {

    @Query("""
           select l from EscalationLog l
           left join fetch l.employee
           left join fetch l.manager
           order by l.createdAt desc
           """)
    List<EscalationLog> findAllWithPeople();

    @Query("""
           select l from EscalationLog l
           where l.ruleType = :ruleType and l.employee.id = :employeeId
             and l.cycle.id = :cycleId and l.quarter is null
           order by l.createdAt desc
           """)
    List<EscalationLog> findLiveForCycle(@Param("ruleType") String ruleType,
                                         @Param("employeeId") UUID employeeId,
                                         @Param("cycleId") UUID cycleId);

    @Query("""
           select l from EscalationLog l
           where l.ruleType = :ruleType and l.employee.id = :employeeId
             and l.cycle.id = :cycleId and l.quarter = :quarter
           order by l.createdAt desc
           """)
    List<EscalationLog> findLiveForQuarter(@Param("ruleType") String ruleType,
                                           @Param("employeeId") UUID employeeId,
                                           @Param("cycleId") UUID cycleId,
                                           @Param("quarter") Quarter quarter);

    @Query("""
           select l from EscalationLog l
           join fetch l.employee e
           join fetch l.manager m
           where e.manager.id = :managerId
           order by l.createdAt desc
           """)
    List<EscalationLog> findForManager(@Param("managerId") UUID managerId);

    List<EscalationLog> findByEmployeeIdOrderByCreatedAtDesc(UUID employeeId);
}
