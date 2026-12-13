package com.shiftmate.repository;

import com.shiftmate.domain.Notification;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("select n from Notification n where n.user.id = :uid order by n.createdAt desc, n.id desc")
    List<Notification> findLatest(@Param("uid") Long userId, Pageable page);

    @Query("select count(n) from Notification n where n.user.id = :uid and n.seen = false")
    long countUnseen(@Param("uid") Long userId);

    @Modifying
    @Query("update Notification n set n.seen = true where n.user.id = :uid and n.seen = false")
    int markAllSeen(@Param("uid") Long userId);
}
