package com.goalpilot.repo;

import com.goalpilot.domain.Achievement;
import com.goalpilot.domain.Quarter;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AchievementRepository extends JpaRepository<Achievement, UUID> {

    Optional<Achievement> findByGoalIdAndQuarterAndCycleId(UUID goalId, Quarter quarter, UUID cycleId);

    List<Achievement> findByGoalId(UUID goalId);

    @Query("""
           select a from Achievement a
           join fetch a.goal g
           join fetch g.sheet s
           where s.employee.id = :employeeId and a.quarter = :quarter and a.cycle.id = :cycleId
           """)
    List<Achievement> findForEmployeeQuarter(@Param("employeeId") UUID employeeId,
                                             @Param("quarter") Quarter quarter,
                                             @Param("cycleId") UUID cycleId);

    @Query("""
           select a from Achievement a
           join fetch a.goal g
           where g.id in :goalIds
           """)
    List<Achievement> findByGoalIdIn(@Param("goalIds") Collection<UUID> goalIds);

    /**
     * "Does this employee have a submitted achievement for this quarter and cycle?"
     * achievements has no employee_id, so the employee is resolved through
     * achievements -> goals -> goal_sheets.
     */
    @Query("""
           select count(a) from Achievement a
           where a.quarter = :quarter
             and a.cycle.id = :cycleId
             and a.submittedAt is not null
             and a.goal.sheet.employee.id = :employeeId
           """)
    long countSubmittedForEmployee(@Param("employeeId") UUID employeeId,
                                   @Param("quarter") Quarter quarter,
                                   @Param("cycleId") UUID cycleId);

    /** Distinct employees with at least one submitted achievement, in one query. */
    @Query("""
           select distinct a.goal.sheet.employee.id from Achievement a
           where a.quarter = :quarter
             and a.cycle.id = :cycleId
             and a.submittedAt is not null
             and a.goal.sheet.employee.id in :employeeIds
           """)
    List<UUID> findEmployeesWithSubmitted(@Param("employeeIds") Collection<UUID> employeeIds,
                                          @Param("quarter") Quarter quarter,
                                          @Param("cycleId") UUID cycleId);

    /** All achievements for a cycle with goal/sheet/employee fetched (analytics). */
    @Query("""
           select a from Achievement a
           join fetch a.goal g
           join fetch g.sheet s
           join fetch s.employee e
           where a.cycle.id = :cycleId
           """)
    List<Achievement> findAllForCycle(@Param("cycleId") UUID cycleId);
}
