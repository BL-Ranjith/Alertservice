package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AlertThresholdRepository extends JpaRepository<AlertThreshold, Long> {

    List<AlertThreshold> findByUserId(String userId);

    List<AlertThreshold> findByUserIdAndStatus(String userId, ThresholdStatus status);

    Optional<AlertThreshold> findByUserIdAndStockId(String userId, Long stockId);

    boolean existsByUserIdAndStockId(String userId, Long stockId);

    Optional<AlertThreshold> findByUserIdAndTickerSymbol(String userId, String tickerSymbol);

    boolean existsByUserIdAndTickerSymbol(String userId, String tickerSymbol);

    List<AlertThreshold> findByTickerSymbolIgnoreCase(String tickerSymbol);

    void deleteByUserIdAndStockId(String userId, Long stockId);

    void deleteByUserId(String userId);

    @Query("SELECT DISTINCT a.userId FROM AlertThreshold a")
    List<String> findDistinctUserIds();
}
