package com.shiftmate.repository;

import com.shiftmate.domain.SosAlert;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SosAlertRepository extends JpaRepository<SosAlert, Long> {

    List<SosAlert> findTop50ByOrderByCreatedAtDesc();

    long countByResolvedFalse();
}
