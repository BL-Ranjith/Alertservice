package com.portfolio.alert.service;

import com.portfolio.alert.dto.PortfolioSummaryDto;
import com.portfolio.alert.dto.StockValuationDto;

/**
 * Service for US9 real-time portfolio valuation, gain/loss computation, and threshold crossing evaluation.
 */
public interface PortfolioValuationService {

    PortfolioSummaryDto getPortfolioSummary(String userId);

    StockValuationDto getStockValuation(String userId, Long stockId);
}
