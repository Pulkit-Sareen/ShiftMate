package com.shiftmate.repository;

import com.shiftmate.domain.PushSubscription;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    @Query("select p from PushSubscription p where p.user.id = :uid")
    List<PushSubscription> findForUser(@Param("uid") Long userId);

    List<PushSubscription> findByEndpoint(String endpoint);
}
