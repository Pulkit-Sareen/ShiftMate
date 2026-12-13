package com.shiftmate.repository;

import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShiftRepository extends JpaRepository<Shift, Long> {

    List<Shift> findByBusinessIdOrderByStartAtDesc(Long businessId);

    @Query("select s from Shift s where s.status = :status and s.startAt > :now order by s.startAt asc")
    List<Shift> findUpcoming(@Param("status") ShiftStatus status, @Param("now") LocalDateTime now);

    List<Shift> findByStatusAndStartAtLessThanEqual(ShiftStatus status, LocalDateTime time);

    List<Shift> findByStatusAndEndAtBefore(ShiftStatus status, LocalDateTime time);

    List<Shift> findByStartAtBetween(LocalDateTime from, LocalDateTime to);

    long countByStatus(ShiftStatus status);

    /**
     * Atomically takes one slot. The WHERE clause only matches if a slot is
     * still free, and the database runs the check + increment as one step,
     * so two students can never both get the last slot.
     *
     * @return 1 if a slot was taken, 0 if the shift is already full / not open
     */
    @Modifying(flushAutomatically = true)
    @Query("update Shift s set s.filledCount = s.filledCount + 1 "
            + "where s.id = :id and s.filledCount < s.slots and s.status = :open")
    int claimSlot(@Param("id") Long id, @Param("open") ShiftStatus open);

    @Modifying(flushAutomatically = true)
    @Query("update Shift s set s.filledCount = s.filledCount - 1 where s.id = :id and s.filledCount > 0")
    int releaseSlot(@Param("id") Long id);

    @Query("select s.jobRole, count(s) from Shift s group by s.jobRole")
    List<Object[]> countByJobRole();

    @Query("select coalesce(sum(s.filledCount), 0), coalesce(sum(s.slots), 0) from Shift s where s.status <> :excluded")
    List<Object[]> filledAndSlots(@Param("excluded") ShiftStatus excluded);
}
