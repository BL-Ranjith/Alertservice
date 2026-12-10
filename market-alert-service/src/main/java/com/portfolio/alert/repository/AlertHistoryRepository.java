package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertHistory;
import com.portfolio.alert.entity.AlertType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AlertHistoryRepository extends JpaRepository<AlertHistory, Long> {

    List<AlertHistory> findByUserIdOrderByTriggeredAtDesc(String userId);

    List<AlertHistory> findByUserIdAndStockIdOrderByAlertTypeAsc(String userId, Long stockId);

    Optional<AlertHistory> findByUserIdAndStockIdAndAlertType(String userId, Long stockId, AlertType alertType);
}
