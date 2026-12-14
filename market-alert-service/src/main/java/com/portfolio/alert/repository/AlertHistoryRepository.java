package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertHistory;
import com.portfolio.alert.entity.AlertType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AlertHistoryRepository extends JpaRepository<AlertHistory, Long> {

    Optional<AlertHistory> findFirstByEventId(String eventId);

    List<AlertHistory> findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc(String userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertHistory h SET h.isCleared = true WHERE h.userId = :userId AND h.isCleared = false")
    int markAllClearedByUserId(@Param("userId") String userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertHistory h SET h.isCleared = true "
            + "WHERE h.userId = :userId AND UPPER(h.tickerSymbol) = UPPER(:tickerSymbol) AND h.isCleared = false")
    int markClearedByUserIdAndTicker(@Param("userId") String userId, @Param("tickerSymbol") String tickerSymbol);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertHistory h SET h.isCleared = true "
            + "WHERE h.userId = :userId AND UPPER(h.tickerSymbol) = UPPER(:tickerSymbol) "
            + "AND h.alertType = :alertType AND h.isCleared = false")
    int markClearedByUserIdAndTickerAndAlertType(
            @Param("userId") String userId,
            @Param("tickerSymbol") String tickerSymbol,
            @Param("alertType") AlertType alertType);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertHistory h SET h.isCleared = true "
            + "WHERE h.id = :id AND h.userId = :userId AND h.isCleared = false")
    int markClearedByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);
}
