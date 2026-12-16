package com.portfolio.alert.repository;

import com.portfolio.alert.entity.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class MarketEventRepositoryTest {

    @Autowired
    private MarketEventRepository marketEventRepository;

    @Autowired
    private MarketEventPreferenceRepository preferenceRepository;

    @Test
    @DisplayName("US12 Repository: Persist, query, mark read, and clear market events and preferences")
    void marketEventsAndPreferencesCrud_Success() {
        MarketEventPreference pref = new MarketEventPreference("investor@example.com");
        pref.setEmailEnabled(true);
        pref.setMinSeverity(EventSeverity.MEDIUM);
        pref.setCooldownSeconds(90);
        MarketEventPreference savedPref = preferenceRepository.save(pref);
        assertNotNull(savedPref.getId());
        assertTrue(preferenceRepository.findByUserId("investor@example.com").isPresent());

        MarketEvent event = new MarketEvent();
        event.setEventKey("evt-101");
        event.setUserId("investor@example.com");
        event.setTickerSymbol("RELIANCE");
        event.setCompanyName("Reliance Industries");
        event.setHoldingId(5L);
        event.setStockId(1L);
        event.setPortfolioLinked(true);
        event.setCategory(MarketEventCategory.VOLUME_SPIKE);
        event.setEventType(MarketEventType.VOLUME_SPIKE);
        event.setSeverity(EventSeverity.HIGH);
        event.setTitle("Volume spike");
        event.setDescription("Traded volume is 2.4x rolling baseline.");
        event.setObservedValue(new BigDecimal("240000"));
        event.setBaselineValue(new BigDecimal("100000"));
        event.setDeviationPercent(new BigDecimal("140.00"));
        event.setMetricUnit("x");
        event.setCurrentPrice(new BigDecimal("1285.50"));
        event.setVolume(240_000L);
        event.setDetectedAt(LocalDateTime.now());

        MarketEvent saved = marketEventRepository.save(event);
        assertNotNull(saved.getId());
        assertEquals(MarketEventStatus.UNREAD, saved.getStatus());

        List<MarketEvent> active = marketEventRepository.findByUserIdAndIsClearedFalseOrderByDetectedAtDesc("investor@example.com");
        assertEquals(1, active.size());

        int readCount = marketEventRepository.markAllReadByUserId(
                "investor@example.com", MarketEventStatus.UNREAD, MarketEventStatus.READ, LocalDateTime.now());
        assertEquals(1, readCount);

        int cleared = marketEventRepository.markClearedByIdAndUserId(
                saved.getId(), "investor@example.com", MarketEventStatus.CLEARED);
        assertEquals(1, cleared);
        assertTrue(marketEventRepository.findByUserIdAndIsClearedFalseOrderByDetectedAtDesc("investor@example.com").isEmpty());
    }
}
