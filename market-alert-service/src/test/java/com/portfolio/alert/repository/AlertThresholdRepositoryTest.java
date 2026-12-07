package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class AlertThresholdRepositoryTest {

    @Autowired
    private AlertThresholdRepository repository;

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
}
