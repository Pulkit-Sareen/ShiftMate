package com.shiftmate.repository;

import com.shiftmate.domain.AvailabilityWindow;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvailabilityRepository extends JpaRepository<AvailabilityWindow, Long> {

    List<AvailabilityWindow> findByStudentIdAndEndAtAfterOrderByStartAtAsc(Long studentId, LocalDateTime after);
}
