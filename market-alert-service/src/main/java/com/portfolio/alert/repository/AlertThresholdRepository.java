package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertThreshold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AlertThresholdRepository extends JpaRepository<AlertThreshold, Long> {

    List<AlertThreshold> findByUserId(String userId);

    Optional<AlertThreshold> findByUserIdAndStockSymbol(String userId, String stockSymbol);

    boolean existsByUserIdAndStockSymbol(String userId, String stockSymbol);

    void deleteByUserIdAndStockSymbol(String userId, String stockSymbol);
}
