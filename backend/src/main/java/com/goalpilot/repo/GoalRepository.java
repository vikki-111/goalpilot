package com.goalpilot.repo;

import com.goalpilot.domain.Goal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoalRepository extends JpaRepository<Goal, UUID> {

    List<Goal> findBySheetIdOrderBySortOrder(UUID sheetId);

    List<Goal> findBySheetIdInOrderBySortOrder(Collection<UUID> sheetIds);

    @Query("select g from Goal g join fetch g.sheet s join fetch s.employee where g.id = :id")
    java.util.Optional<Goal> findByIdWithSheetAndEmployee(@Param("id") UUID id);

    @Query("select g.id from Goal g where g.sheet.id = :sheetId")
    List<UUID> findIdsBySheetId(@Param("sheetId") UUID sheetId);

    /** One row per sheet: [sheetId, goalCount, totalWeightage]. Replaces per-sheet queries. */
    @Query("""
           select g.sheet.id, count(g), coalesce(sum(g.weightage), 0)
           from Goal g
           where g.sheet.id in :sheetIds
           group by g.sheet.id
           """)
    List<Object[]> summarizeBySheetIds(@Param("sheetIds") Collection<UUID> sheetIds);

    /** All goals for a cycle's sheets in one query (avoids lazy navigation per row). */
    @Query("""
           select g from Goal g
           join fetch g.sheet s
           join fetch s.employee e
           left join fetch g.thrustArea
           where s.cycle.id = :cycleId
           order by s.id, g.sortOrder
           """)
    List<Goal> findAllForCycle(@Param("cycleId") UUID cycleId);
}
