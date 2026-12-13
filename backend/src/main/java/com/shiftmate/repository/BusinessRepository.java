package com.shiftmate.repository;

import com.shiftmate.domain.Business;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessRepository extends JpaRepository<Business, Long> {

    List<Business> findAllByOrderByVerifiedAscCreatedAtDesc();

    long countByVerifiedFalse();
}
