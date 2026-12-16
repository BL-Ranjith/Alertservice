package com.portfolio.alert.repository;

import com.portfolio.alert.entity.MarketEvent;
import com.portfolio.alert.entity.MarketEventStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface MarketEventRepository extends JpaRepository<MarketEvent, Long> {

    List<MarketEvent> findByUserIdAndIsClearedFalseOrderByDetectedAtDesc(String userId);

    Optional<MarketEvent> findByIdAndUserIdAndIsClearedFalse(Long id, String userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MarketEvent e SET e.status = :readStatus, e.readAt = :now "
            + "WHERE e.userId = :userId AND e.status = :unreadStatus AND e.isCleared = false")
    int markAllReadByUserId(
            @Param("userId") String userId,
            @Param("unreadStatus") MarketEventStatus unreadStatus,
            @Param("readStatus") MarketEventStatus readStatus,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MarketEvent e SET e.isCleared = true, e.status = :clearedStatus "
            + "WHERE e.userId = :userId AND e.isCleared = false")
    int markAllClearedByUserId(
            @Param("userId") String userId,
            @Param("clearedStatus") MarketEventStatus clearedStatus);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MarketEvent e SET e.isCleared = true, e.status = :clearedStatus "
            + "WHERE e.id = :id AND e.userId = :userId AND e.isCleared = false")
    int markClearedByIdAndUserId(
            @Param("id") Long id,
            @Param("userId") String userId,
            @Param("clearedStatus") MarketEventStatus clearedStatus);
}
