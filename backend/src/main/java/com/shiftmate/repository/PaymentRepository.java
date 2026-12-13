package com.shiftmate.repository;

import com.shiftmate.domain.Payment;
import com.shiftmate.domain.PaymentStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @Query("select p from Payment p where p.application.id = :appId")
    Optional<Payment> findForApplication(@Param("appId") Long applicationId);

    @Query("select p from Payment p where p.application.shift.business.id = :bid order by p.createdAt desc")
    List<Payment> findForBusiness(@Param("bid") Long businessId);

    @Query("select p from Payment p where p.application.student.id = :sid order by p.createdAt desc")
    List<Payment> findForStudent(@Param("sid") Long studentId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = :status")
    BigDecimal sumByStatus(@Param("status") PaymentStatus status);
}
