package com.portfolio.alert.scheduler;

import com.portfolio.alert.service.LivePriceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically polls the friend's live NSE stock price API (`http://10.7.60.155:8082/api/stocks/prices`)
 * to keep in-memory valuations up-to-date and trigger RabbitMQ threshold alerts automatically.
 */
@Component
@ConditionalOnProperty(value = "app.external.stock-sync.enabled", havingValue = "true", matchIfMissing = true)
public class LivePriceSyncScheduler {

    private static final Logger logger = LoggerFactory.getLogger(LivePriceSyncScheduler.class);

    private final LivePriceService livePriceService;

    public LivePriceSyncScheduler(LivePriceService livePriceService) {
        this.livePriceService = livePriceService;
    }

    @Scheduled(fixedDelayString = "${app.external.stock-sync.interval-ms:10000}")
    public void syncLivePrices() {
        int updated = livePriceService.syncFromExternalApi().size();
        if (updated > 0) {
            logger.debug("Scheduled live price sync updated {} stock(s)", updated);
        }
    }
}
