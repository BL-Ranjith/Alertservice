package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertHistory;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.AlertType;
import com.portfolio.alert.entity.ThresholdStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class AlertThresholdRepositoryTest {

    @Autowired
    private AlertThresholdRepository repository;

    @Autowired
    private AlertHistoryRepository alertHistoryRepository;

    @Test
    @DisplayName("US8 Repository: Persist, retrieve, check existence, and delete alert threshold")
    void crudOperations_Success() {
        AlertThreshold threshold = new AlertThreshold();
        threshold.setUserId("user999@example.com");
        threshold.setStockId(15L);
        threshold.setTickerSymbol("HDFCBANK");
        threshold.setUpperThresholdPercent(new BigDecimal("5.50"));
        threshold.setLowerThresholdPercent(new BigDecimal("-2.50"));

        AlertThreshold saved = repository.save(threshold);
        assertNotNull(saved.getId());
        assertEquals(ThresholdStatus.ACTIVE, saved.getStatus());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        assertTrue(repository.existsByUserIdAndStockId("user999@example.com", 15L));
        assertTrue(repository.existsByUserIdAndTickerSymbol("user999@example.com", "HDFCBANK"));

        List<AlertThreshold> list = repository.findByUserId("user999@example.com");
        assertEquals(1, list.size());
        assertEquals(1, repository.findByUserIdAndStatus("user999@example.com", ThresholdStatus.ACTIVE).size());
        assertEquals(0, repository.findByUserIdAndStatus("user999@example.com", ThresholdStatus.INACTIVE).size());

        Optional<AlertThreshold> fetchedById = repository.findByUserIdAndStockId("user999@example.com", 15L);
        assertTrue(fetchedById.isPresent());
        assertEquals("HDFCBANK", fetchedById.get().getTickerSymbol());
        assertEquals(new BigDecimal("5.50"), fetchedById.get().getUpperThresholdPercent());

        Optional<AlertThreshold> fetchedByTicker = repository.findByUserIdAndTickerSymbol("user999@example.com", "HDFCBANK");
        assertTrue(fetchedByTicker.isPresent());
        assertEquals(15L, fetchedByTicker.get().getStockId());

        repository.delete(saved);
        assertFalse(repository.existsByUserIdAndStockId("user999@example.com", 15L));
    }

    @Test
    @DisplayName("US10 AlertHistory Repository: Save with is_cleared=0, fetch visible only, and clear to is_cleared=1")
    void alertHistoryCrudAndClear_Success() {
        AlertHistory upper = new AlertHistory();
        upper.setThresholdId(1L);
        upper.setUserId("user999@example.com");
        upper.setStockId(15L);
        upper.setTickerSymbol("HDFCBANK");
        upper.setAlertType(AlertType.UPPER);
        upper.setAlertTypeLabel("Upper threshold");
        upper.setThresholdPercent(new BigDecimal("5.50"));
        upper.setMessage("UPPER Threshold Breached! HDFCBANK is up 6.00%");
        upper.setTriggeredAt(LocalDateTime.now().minusMinutes(5));

        AlertHistory lower = new AlertHistory();
        lower.setThresholdId(1L);
        lower.setUserId("user999@example.com");
        lower.setStockId(15L);
        lower.setTickerSymbol("HDFCBANK");
        lower.setAlertType(AlertType.LOWER);
        lower.setAlertTypeLabel("Lower threshold");
        lower.setThresholdPercent(new BigDecimal("-2.50"));
        lower.setMessage("LOWER Threshold Breached! HDFCBANK is down 3.00%");
        lower.setTriggeredAt(LocalDateTime.now());

        AlertHistory savedUpper = alertHistoryRepository.save(upper);
        alertHistoryRepository.save(lower);

        assertFalse(savedUpper.isCleared());
        List<AlertHistory> visible = alertHistoryRepository
                .findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc("user999@example.com");
        assertEquals(2, visible.size());
        assertEquals(AlertType.LOWER, visible.get(0).getAlertType());

        int updated = alertHistoryRepository.markClearedByUserIdAndTickerAndAlertType(
                "user999@example.com", "HDFCBANK", AlertType.UPPER);
        assertEquals(1, updated);

        visible = alertHistoryRepository
                .findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc("user999@example.com");
        assertEquals(1, visible.size());
        assertEquals(AlertType.LOWER, visible.get(0).getAlertType());

        assertEquals(1, alertHistoryRepository.markAllClearedByUserId("user999@example.com"));
        assertTrue(alertHistoryRepository
                .findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc("user999@example.com").isEmpty());
    }
}
