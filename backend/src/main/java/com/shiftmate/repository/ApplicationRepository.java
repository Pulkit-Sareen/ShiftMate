package com.shiftmate.repository;

import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    Optional<Application> findByShiftIdAndStudentId(Long shiftId, Long studentId);

    List<Application> findByShiftIdOrderByMatchScoreDesc(Long shiftId);

    @Query("select a from Application a where a.student.id = :sid order by a.shift.startAt desc")
    List<Application> findForStudent(@Param("sid") Long studentId);

    /** The student's bookings that haven't finished yet (used to stop double-booking). */
    @Query("select a from Application a where a.student.id = :sid and a.status in :statuses and a.shift.endAt > :now")
    List<Application> findOpenBookings(@Param("sid") Long studentId,
                                       @Param("statuses") Collection<ApplicationStatus> statuses,
                                       @Param("now") LocalDateTime now);

    List<Application> findByStatusAndOfferExpiresAtBefore(ApplicationStatus status, LocalDateTime time);

    @Query("select a from Application a where a.status = :status and a.shift.endAt < :time")
    List<Application> findByStatusAndShiftEndedBefore(@Param("status") ApplicationStatus status,
                                                      @Param("time") LocalDateTime time);

    @Query("select a from Application a where a.status = :status and a.reminderSent = false "
            + "and a.shift.startAt > :now and a.shift.startAt < :until")
    List<Application> findNeedingReminder(@Param("status") ApplicationStatus status,
                                          @Param("now") LocalDateTime now,
                                          @Param("until") LocalDateTime until);

    @Query("select count(a) from Application a where a.shift.id = :shiftId and a.status = :status "
            + "and a.offerExpiresAt > :now")
    long countActiveOffers(@Param("shiftId") Long shiftId, @Param("status") ApplicationStatus status,
                           @Param("now") LocalDateTime now);

    long countByStatus(ApplicationStatus status);
}
