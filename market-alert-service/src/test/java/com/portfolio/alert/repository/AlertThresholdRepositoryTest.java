package com.portfolio.alert.repository;

import com.portfolio.alert.entity.AlertThreshold;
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
        threshold.setUserId("user999");
        threshold.setStockSymbol("HDFCBANK");
        threshold.setUpperThresholdPercent(new BigDecimal("5.50"));
        threshold.setLowerThresholdPercent(new BigDecimal("-2.50"));

        AlertThreshold saved = repository.save(threshold);
        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        boolean exists = repository.existsByUserIdAndStockSymbol("user999", "HDFCBANK");
        assertTrue(exists);

        List<AlertThreshold> list = repository.findByUserId("user999");
        assertEquals(1, list.size());

        Optional<AlertThreshold> fetched = repository.findByUserIdAndStockSymbol("user999", "HDFCBANK");
        assertTrue(fetched.isPresent());
        assertEquals(new BigDecimal("5.50"), fetched.get().getUpperThresholdPercent());

        repository.delete(saved);
        assertFalse(repository.existsByUserIdAndStockSymbol("user999", "HDFCBANK"));
    }
}
