package com.shiftmate.repository;

import com.shiftmate.domain.Rating;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RatingRepository extends JpaRepository<Rating, Long> {

    @Query("select count(r) from Rating r where r.application.id = :appId and r.fromUser.id = :fromId")
    long countByApplicationAndFrom(@Param("appId") Long applicationId, @Param("fromId") Long fromUserId);

    @Query("select r from Rating r where r.toUser.id = :uid order by r.createdAt desc")
    List<Rating> findReceived(@Param("uid") Long userId);

    default boolean alreadyRated(Long applicationId, Long fromUserId) {
        return countByApplicationAndFrom(applicationId, fromUserId) > 0;
    }
}
