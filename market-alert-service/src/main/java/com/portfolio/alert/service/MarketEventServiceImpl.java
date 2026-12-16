package com.portfolio.alert.service;

import com.portfolio.alert.client.ExternalStockPriceClient;
import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.client.PortfolioServiceClient.StockInfo;
import com.portfolio.alert.config.MarketEventDetectionProperties;
import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.*;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertThresholdRepository;
import com.portfolio.alert.repository.MarketEventPreferenceRepository;
import com.portfolio.alert.repository.MarketEventRepository;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Core US12 engine: ingests live/simulated price & volume ticks, maintains rolling baselines per ticker,
 * detects unusual price movements, volume spikes, and elevated volatility, suppresses duplicates via
 * cooldown keys, links to portfolio holdings, persists events, and pushes SSE/email notifications.
 */
@Service
public class MarketEventServiceImpl implements MarketEventService {

    private static final Logger logger = LoggerFactory.getLogger(MarketEventServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter DISPLAY_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");
    public static final String DISCLAIMER_TEXT =
            "Informational portfolio analytics and market signals based on rolling price/volume baselines. "
                    + "They do not guarantee future performance or constitute personalised investment advice.";

    private final MarketEventRepository marketEventRepository;
    private final MarketEventPreferenceRepository preferenceRepository;
    private final AlertThresholdRepository alertThresholdRepository;
    private final PortfolioServiceClient portfolioServiceClient;
    private final EmailNotificationService emailNotificationService;
    private final MarketEventDetectionProperties props;

    private final Map<String, TickerWindow> windowsByTicker = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> cooldownCache = new ConcurrentHashMap<>();
    private final Set<String> registeredUsers = ConcurrentHashMap.newKeySet();
    private final Map<String, CachedHoldings> holdingsCache = new ConcurrentHashMap<>();
    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

    @Autowired
    public MarketEventServiceImpl(
            MarketEventRepository marketEventRepository,
            MarketEventPreferenceRepository preferenceRepository,
            AlertThresholdRepository alertThresholdRepository,
            PortfolioServiceClient portfolioServiceClient,
            EmailNotificationService emailNotificationService,
            MarketEventDetectionProperties props) {
        this.marketEventRepository = marketEventRepository;
        this.preferenceRepository = preferenceRepository;
        this.alertThresholdRepository = alertThresholdRepository;
        this.portfolioServiceClient = portfolioServiceClient;
        this.emailNotificationService = emailNotificationService;
        this.props = props;
    }

    @Override
    @Transactional
    public MarketTickIngestResponse processMarketTick(StockPriceEvent event) {
        return evaluateAndPersistTick(event, false);
    }

    private MarketTickIngestResponse evaluateAndPersistTick(StockPriceEvent event, boolean bypassCooldown) {
        LocalDateTime now = LocalDateTime.now();
        String validationRejection = validateTick(event, now);
        if (validationRejection != null) {
            String rawTicker = event != null ? event.getTickerSymbol() : null;
            logger.warn("Rejected market tick [ticker='{}']: {}", rawTicker, validationRejection);
            auditLogger.warn("ACTION=MARKET_EVENT_INGEST | STATUS=REJECTED | ticker='{}' | reason='{}'",
                    rawTicker, validationRejection);
            return new MarketTickIngestResponse(false, "REJECTED", rawTicker, 0, List.of(), validationRejection, now);
        }

        String ticker = ExternalStockPriceClient.normalizeExternalTicker(event.getTickerSymbol());
        BigDecimal price = event.getPrice().setScale(2, RoundingMode.HALF_UP);
        Long volume = event.getVolume();
        LocalDateTime tickTime = event.getTimestamp() != null ? event.getTimestamp() : now;

        TickerWindow window = windowsByTicker.computeIfAbsent(ticker, k -> new TickerWindow());
        List<DetectedSignal> signals;
        synchronized (window) {
            if (window.lastTimestamp != null && tickTime.isBefore(window.lastTimestamp)) {
                String msg = "Out-of-order timestamp " + tickTime + " precedes last processed " + window.lastTimestamp;
                logger.warn("Skipping out-of-order market tick for '{}': {}", ticker, msg);
                auditLogger.warn("ACTION=MARKET_EVENT_INGEST | STATUS=REJECTED_OUT_OF_ORDER | ticker='{}' | reason='{}'",
                        ticker, msg);
                return new MarketTickIngestResponse(false, "REJECTED_OUT_OF_ORDER", ticker, 0, List.of(), msg, now);
            }

            signals = detectSignals(ticker, price, volume, window);
            window.append(price, volume, tickTime, props.getRollingWindowSize());
        }

        if (signals.isEmpty()) {
            return new MarketTickIngestResponse(true, "PROCESSED_NO_SIGNAL", ticker, 0, List.of(),
                    "Tick recorded in rolling baseline; no unusual activity detected.", now);
        }

        List<MarketEventResponse> persistedResponses = dispatchSignalsToUsers(ticker, price, volume, tickTime, signals, bypassCooldown);
        return new MarketTickIngestResponse(
                true,
                "DETECTED",
                ticker,
                persistedResponses.size(),
                persistedResponses,
                "Detected " + signals.size() + " market signal(s) for " + ticker + ".",
                now
        );
    }

    private String validateTick(StockPriceEvent event, LocalDateTime now) {
        if (event == null) {
            return "Market tick payload is null.";
        }
        String ticker = ExternalStockPriceClient.normalizeExternalTicker(event.getTickerSymbol());
        if (ticker == null || ticker.isBlank()) {
            return "Missing or blank ticker symbol.";
        }
        if (event.getPrice() == null || event.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return "Invalid stock price (must be > 0).";
        }
        if (event.getVolume() != null && event.getVolume() < 0) {
            return "Invalid negative volume: " + event.getVolume();
        }
        if (event.getTimestamp() != null) {
            if (event.getTimestamp().isAfter(now.plusSeconds(props.getMaxFutureSkewSeconds()))) {
                return "Tick timestamp is too far in the future: " + event.getTimestamp();
            }
            if (event.getTimestamp().isBefore(now.minusMinutes(props.getMaxStaleMinutes()))) {
                return "Delayed/stale tick timestamp older than " + props.getMaxStaleMinutes() + " minute(s): " + event.getTimestamp();
            }
        }
        return null;
    }

    private List<DetectedSignal> detectSignals(String ticker, BigDecimal currentPrice, Long currentVolume, TickerWindow window) {
        List<DetectedSignal> signals = new ArrayList<>();

        // 1. Price movement vs rolling price baseline
        if (window.prices.size() >= props.getMinPriceSamples()) {
            BigDecimal baselinePrice = window.meanPrice();
            if (baselinePrice.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal pctDiff = currentPrice.subtract(baselinePrice)
                        .divide(baselinePrice, 6, RoundingMode.HALF_UP)
                        .multiply(HUNDRED)
                        .setScale(2, RoundingMode.HALF_UP);
                BigDecimal absPct = pctDiff.abs();
                EventSeverity priceSeverity = classifySeverity(
                        absPct,
                        props.getPriceLowPercent(),
                        props.getPriceMediumPercent(),
                        props.getPriceHighPercent(),
                        props.getPriceCriticalPercent());
                if (priceSeverity != null) {
                    boolean up = pctDiff.compareTo(BigDecimal.ZERO) >= 0;
                    MarketEventType eventType = up ? MarketEventType.PRICE_SURGE : MarketEventType.PRICE_DROP;
                    String direction = up ? "up" : "down";
                    String desc = String.format("Price moved %s %s%% against its rolling baseline of ₹%s.",
                            direction, absPct, baselinePrice.setScale(2, RoundingMode.HALF_UP));
                    signals.add(new DetectedSignal(
                            MarketEventCategory.PRICE_MOVEMENT,
                            eventType,
                            priceSeverity,
                            "Unusual price movement",
                            desc,
                            currentPrice.setScale(4, RoundingMode.HALF_UP),
                            baselinePrice.setScale(4, RoundingMode.HALF_UP),
                            pctDiff,
                            "%"
                    ));
                }
            }
        }

        // 2. Volume spike vs rolling volume baseline
        if (currentVolume != null && currentVolume > 0 && window.volumes.size() >= props.getMinVolumeSamples()) {
            BigDecimal avgVolume = window.meanVolume();
            if (avgVolume.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal observedVol = BigDecimal.valueOf(currentVolume).setScale(4, RoundingMode.HALF_UP);
                BigDecimal ratio = observedVol.divide(avgVolume, 2, RoundingMode.HALF_UP);
                EventSeverity volSeverity = classifySeverity(
                        ratio,
                        null,
                        props.getVolumeMediumRatio(),
                        props.getVolumeHighRatio(),
                        props.getVolumeCriticalRatio());
                if (volSeverity != null) {
                    BigDecimal deviationPct = ratio.subtract(BigDecimal.ONE).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);
                    String desc = String.format("Traded volume (%d) is approximately %sx its rolling baseline (%s).",
                            currentVolume, ratio, avgVolume.setScale(0, RoundingMode.HALF_UP));
                    signals.add(new DetectedSignal(
                            MarketEventCategory.VOLUME_SPIKE,
                            MarketEventType.VOLUME_SPIKE,
                            volSeverity,
                            "Volume spike",
                            desc,
                            observedVol,
                            avgVolume.setScale(4, RoundingMode.HALF_UP),
                            deviationPct,
                            "x"
                    ));
                }
            }
        }

        // 3. Elevated short-term volatility (rolling sample stddev of tick returns including candidate tick)
        if (window.prices.size() >= props.getMinVolatilitySamples()) {
            BigDecimal candidateStdDev = window.computeReturnStdDevWithCandidate(currentPrice);
            EventSeverity volatilitySeverity = classifySeverity(
                    candidateStdDev,
                    null,
                    props.getVolatilityMediumPercent(),
                    props.getVolatilityHighPercent(),
                    props.getVolatilityCriticalPercent());
            if (volatilitySeverity != null) {
                BigDecimal priorStdDev = window.computeCurrentReturnStdDev();
                String desc = String.format("Short-term price volatility reached %s%% (rolling stddev vs baseline %s%%).",
                        candidateStdDev, priorStdDev);
                signals.add(new DetectedSignal(
                        MarketEventCategory.VOLATILITY,
                        MarketEventType.VOLATILITY_SPIKE,
                        volatilitySeverity,
                        "Elevated volatility",
                        desc,
                        candidateStdDev.setScale(4, RoundingMode.HALF_UP),
                        priorStdDev.setScale(4, RoundingMode.HALF_UP),
                        candidateStdDev,
                        "stddev%"
                ));
            }
        }

        return signals;
    }

    private EventSeverity classifySeverity(
            BigDecimal value,
            BigDecimal lowThreshold,
            BigDecimal mediumThreshold,
            BigDecimal highThreshold,
            BigDecimal criticalThreshold) {
        if (value == null) {
            return null;
        }
        if (criticalThreshold != null && value.compareTo(criticalThreshold) >= 0) {
            return EventSeverity.CRITICAL;
        }
        if (highThreshold != null && value.compareTo(highThreshold) >= 0) {
            return EventSeverity.HIGH;
        }
        if (mediumThreshold != null && value.compareTo(mediumThreshold) >= 0) {
            return EventSeverity.MEDIUM;
        }
        if (lowThreshold != null && value.compareTo(lowThreshold) >= 0) {
            return EventSeverity.LOW;
        }
        return null;
    }

    private List<MarketEventResponse> dispatchSignalsToUsers(
            String ticker,
            BigDecimal currentPrice,
            Long volume,
            LocalDateTime detectedAt,
            List<DetectedSignal> signals,
            boolean bypassCooldown) {
        Set<String> targetUsers = collectKnownUsers();
        if (targetUsers.isEmpty()) {
            return List.of();
        }

        StockInfo stockInfo = portfolioServiceClient.findStockByTickerIfAvailable(ticker).orElse(null);
        List<MarketEventResponse> createdResponses = new ArrayList<>();

        for (String userId : targetUsers) {
            List<HoldingInfo> holdings = getCachedHoldings(userId);
            HoldingInfo matchedHolding = holdings.stream()
                    .filter(h -> ticker.equalsIgnoreCase(h.tickerSymbol()))
                    .findFirst()
                    .orElse(null);

            MarketEventPreference pref = getOrDefaultPreference(userId);
            if (pref.isPortfolioOnly() && matchedHolding == null) {
                continue;
            }

            for (DetectedSignal signal : signals) {
                if (!pref.isCategoryEnabled(signal.category()) || !signal.severity().isAtLeast(pref.getMinSeverity())) {
                    continue;
                }

                String cooldownKey = userId + "|" + ticker + "|" + signal.eventType().name();
                if (!bypassCooldown && isInCooldown(cooldownKey, pref.getCooldownSeconds(), detectedAt)) {
                    logger.debug("Suppressing duplicate market event [{}] within {}s cooldown",
                            cooldownKey, pref.getCooldownSeconds());
                    continue;
                }

                MarketEvent entity = buildMarketEventEntity(
                        userId, ticker, currentPrice, volume, detectedAt, signal, matchedHolding, stockInfo, pref);

                if (pref.isEmailEnabled()) {
                    boolean sent = emailNotificationService.sendMarketEventEmail(entity);
                    entity.setEmailSent(sent);
                    entity.setNotificationStatus(sent ? "IN_APP_AND_EMAIL_SENT" : "IN_APP_SENT_EMAIL_FAILED");
                } else {
                    entity.setEmailSent(false);
                    entity.setNotificationStatus(pref.isInAppEnabled() ? "IN_APP_SENT" : "STORED_SILENT");
                }

                MarketEvent saved = marketEventRepository.save(entity);
                cooldownCache.put(cooldownKey, detectedAt);

                MarketEventResponse response = toResponse(saved);
                createdResponses.add(response);

                if (pref.isInAppEnabled() && pref.isPushStreamEnabled()) {
                    broadcastToSubscribers(userId, response);
                }

                auditLogger.info("ACTION=MARKET_EVENT_DETECTED | userId='{}' | ticker='{}' | type={} | severity={} | portfolioLinked={}",
                        userId, ticker, saved.getEventType(), saved.getSeverity(), saved.isPortfolioLinked());
            }
        }
        return createdResponses;
    }

    private MarketEvent buildMarketEventEntity(
            String userId,
            String ticker,
            BigDecimal currentPrice,
            Long volume,
            LocalDateTime detectedAt,
            DetectedSignal signal,
            HoldingInfo holding,
            StockInfo stockInfo,
            MarketEventPreference pref) {
        MarketEvent entity = new MarketEvent();
        entity.setEventKey(UUID.randomUUID().toString());
        entity.setUserId(userId);
        entity.setTickerSymbol(ticker);
        entity.setCompanyName(holding != null && holding.companyName() != null
                ? holding.companyName()
                : (stockInfo != null ? stockInfo.companyName() : ticker));
        entity.setStockId(holding != null && holding.stockId() != null
                ? holding.stockId()
                : (stockInfo != null ? stockInfo.id() : null));
        entity.setHoldingId(holding != null ? holding.id() : null);
        entity.setPortfolioLinked(holding != null);
        entity.setCategory(signal.category());
        entity.setEventType(signal.eventType());
        entity.setSeverity(signal.severity());
        entity.setTitle(signal.title());
        entity.setDescription(signal.description());
        entity.setObservedValue(signal.observedValue());
        entity.setBaselineValue(signal.baselineValue());
        entity.setDeviationPercent(signal.deviationPercent());
        entity.setMetricUnit(signal.metricUnit());
        entity.setCurrentPrice(currentPrice);
        entity.setVolume(volume);
        entity.setStatus(MarketEventStatus.UNREAD);
        entity.setIsCleared(false);
        entity.setInAppNotified(pref.isInAppEnabled());
        entity.setDetectedAt(detectedAt);
        return entity;
    }

    private boolean isInCooldown(String key, int cooldownSeconds, LocalDateTime now) {
        if (cooldownSeconds <= 0) {
            return false;
        }
        LocalDateTime lastSent = cooldownCache.get(key);
        if (lastSent == null) {
            return false;
        }
        return Duration.between(lastSent, now).getSeconds() < cooldownSeconds;
    }

    private Set<String> collectKnownUsers() {
        Set<String> users = new LinkedHashSet<>(registeredUsers);
        users.addAll(emittersByUser.keySet());
        try {
            preferenceRepository.findDistinctUserIds().stream()
                    .map(ThresholdHelper::normalizeUserId)
                    .filter(u -> u != null && !u.isBlank())
                    .forEach(users::add);
        } catch (Exception ex) {
            logger.debug("Could not query preference userIds: {}", ex.getMessage());
        }
        try {
            alertThresholdRepository.findDistinctUserIds().stream()
                    .map(ThresholdHelper::normalizeUserId)
                    .filter(u -> u != null && !u.isBlank())
                    .forEach(users::add);
        } catch (Exception ex) {
            logger.debug("Could not query threshold userIds: {}", ex.getMessage());
        }
        return users;
    }

    private List<HoldingInfo> getCachedHoldings(String userId) {
        CachedHoldings cached = holdingsCache.get(userId);
        LocalDateTime now = LocalDateTime.now();
        if (cached != null && Duration.between(cached.fetchedAt(), now).getSeconds() < props.getHoldingsCacheTtlSeconds()) {
            return cached.holdings();
        }
        Optional<List<HoldingInfo>> fetched = portfolioServiceClient.fetchUserHoldingsIfReachable(userId);
        if (fetched != null && fetched.isPresent()) {
            holdingsCache.put(userId, new CachedHoldings(fetched.get(), now));
            return fetched.get();
        }
        return cached != null ? cached.holdings() : List.of();
    }

    @Override
    public MarketEventDashboardResponse getDashboard(
            String userId,
            MarketEventCategory category,
            EventSeverity severity,
            String ticker,
            MarketEventStatus status) {
        String normalizedUser = requireUserId(userId);
        registeredUsers.add(normalizedUser);

        List<MarketEvent> allActive = marketEventRepository.findByUserIdAndIsClearedFalseOrderByDetectedAtDesc(normalizedUser);
        MarketEventSummaryDto summary = computeSummary(allActive);

        String normalizedTicker = ticker != null && !ticker.isBlank()
                ? ExternalStockPriceClient.normalizeExternalTicker(ticker)
                : null;

        List<MarketEventResponse> filtered = allActive.stream()
                .filter(e -> category == null || e.getCategory() == category)
                .filter(e -> severity == null || e.getSeverity() == severity)
                .filter(e -> status == null || e.getStatus() == status)
                .filter(e -> normalizedTicker == null || normalizedTicker.equalsIgnoreCase(e.getTickerSymbol()))
                .map(this::toResponse)
                .collect(Collectors.toList());

        MarketEventDashboardResponse dashboard = new MarketEventDashboardResponse();
        dashboard.setUserId(normalizedUser);
        dashboard.setSummary(summary);
        dashboard.setEvents(filtered);
        dashboard.setPreferences(toPreferenceResponse(getOrDefaultPreference(normalizedUser)));
        dashboard.setDisclaimer(DISCLAIMER_TEXT);
        dashboard.setTimestamp(LocalDateTime.now());
        return dashboard;
    }

    private MarketEventSummaryDto computeSummary(List<MarketEvent> events) {
        long total = events.size();
        long unread = events.stream().filter(e -> e.getStatus() == MarketEventStatus.UNREAD).count();
        long high = events.stream()
                .filter(e -> e.getSeverity() == EventSeverity.HIGH || e.getSeverity() == EventSeverity.CRITICAL)
                .count();
        long priceCount = events.stream().filter(e -> e.getCategory() == MarketEventCategory.PRICE_MOVEMENT).count();
        long volumeCount = events.stream().filter(e -> e.getCategory() == MarketEventCategory.VOLUME_SPIKE).count();
        long volatilityCount = events.stream().filter(e -> e.getCategory() == MarketEventCategory.VOLATILITY).count();
        return new MarketEventSummaryDto(total, unread, high, priceCount, volumeCount, volatilityCount);
    }

    @Override
    public MarketEventResponse getEventDetail(String userId, Long eventId) {
        String normalizedUser = requireUserId(userId);
        MarketEvent entity = marketEventRepository.findByIdAndUserIdAndIsClearedFalse(eventId, normalizedUser)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Market event id=" + eventId + " not found for user '" + normalizedUser + "'"));
        return toResponse(entity);
    }

    @Override
    @Transactional
    public MarketEventResponse markAsRead(String userId, Long eventId) {
        String normalizedUser = requireUserId(userId);
        MarketEvent entity = marketEventRepository.findByIdAndUserIdAndIsClearedFalse(eventId, normalizedUser)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Market event id=" + eventId + " not found for user '" + normalizedUser + "'"));

        if (entity.getStatus() == MarketEventStatus.UNREAD) {
            entity.setStatus(MarketEventStatus.READ);
            entity.setReadAt(LocalDateTime.now());
            entity = marketEventRepository.save(entity);
        }
        auditLogger.info("ACTION=MARKET_EVENT_MARK_READ | userId='{}' | eventId={}", normalizedUser, eventId);
        return toResponse(entity);
    }

    @Override
    @Transactional
    public MarketEventResponse acknowledgeEvent(String userId, Long eventId) {
        String normalizedUser = requireUserId(userId);
        MarketEvent entity = marketEventRepository.findByIdAndUserIdAndIsClearedFalse(eventId, normalizedUser)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Market event id=" + eventId + " not found for user '" + normalizedUser + "'"));

        LocalDateTime now = LocalDateTime.now();
        if (entity.getReadAt() == null) {
            entity.setReadAt(now);
        }
        entity.setStatus(MarketEventStatus.ACKNOWLEDGED);
        entity.setAcknowledgedAt(now);
        entity = marketEventRepository.save(entity);

        auditLogger.info("ACTION=MARKET_EVENT_ACKNOWLEDGE | userId='{}' | eventId={}", normalizedUser, eventId);
        return toResponse(entity);
    }

    @Override
    @Transactional
    public Map<String, Object> markAllAsRead(String userId) {
        String normalizedUser = requireUserId(userId);
        int updated = marketEventRepository.markAllReadByUserId(
                normalizedUser, MarketEventStatus.UNREAD, MarketEventStatus.READ, LocalDateTime.now());
        return Map.of(
                "userId", normalizedUser,
                "updatedCount", updated,
                "status", "READ",
                "timestamp", LocalDateTime.now()
        );
    }

    @Override
    @Transactional
    public Map<String, Object> clearAllEvents(String userId) {
        String normalizedUser = requireUserId(userId);
        int updated = marketEventRepository.markAllClearedByUserId(normalizedUser, MarketEventStatus.CLEARED);
        auditLogger.info("ACTION=MARKET_EVENTS_CLEAR_ALL | userId='{}' | clearedCount={}", normalizedUser, updated);
        return Map.of(
                "userId", normalizedUser,
                "clearedCount", updated,
                "message", "Cleared all market events for user '" + normalizedUser + "'.",
                "timestamp", LocalDateTime.now()
        );
    }

    @Override
    @Transactional
    public Map<String, Object> clearEventById(String userId, Long eventId) {
        String normalizedUser = requireUserId(userId);
        int updated = marketEventRepository.markClearedByIdAndUserId(eventId, normalizedUser, MarketEventStatus.CLEARED);
        if (updated == 0) {
            throw new ResourceNotFoundException(
                    "Active market event id=" + eventId + " not found for user '" + normalizedUser + "'");
        }
        auditLogger.info("ACTION=MARKET_EVENT_CLEAR_ONE | userId='{}' | eventId={}", normalizedUser, eventId);
        return Map.of(
                "userId", normalizedUser,
                "id", eventId,
                "clearedCount", updated,
                "message", "Cleared market event id=" + eventId + " successfully.",
                "timestamp", LocalDateTime.now()
        );
    }

    @Override
    public MarketEventPreferenceResponse getPreferences(String userId) {
        String normalizedUser = requireUserId(userId);
        registeredUsers.add(normalizedUser);
        return toPreferenceResponse(getOrDefaultPreference(normalizedUser));
    }

    @Override
    @Transactional
    public MarketEventPreferenceResponse updatePreferences(String userId, MarketEventPreferenceRequest request) {
        String normalizedUser = requireUserId(userId);
        registeredUsers.add(normalizedUser);
        if (request == null) {
            throw new InvalidThresholdException("Preference request payload must not be null.");
        }

        MarketEventPreference pref = preferenceRepository.findByUserId(normalizedUser)
                .orElseGet(() -> new MarketEventPreference(normalizedUser));

        if (request.getPriceMovementEnabled() != null) {
            pref.setPriceMovementEnabled(request.getPriceMovementEnabled());
        }
        if (request.getVolumeSpikeEnabled() != null) {
            pref.setVolumeSpikeEnabled(request.getVolumeSpikeEnabled());
        }
        if (request.getVolatilityEnabled() != null) {
            pref.setVolatilityEnabled(request.getVolatilityEnabled());
        }
        if (request.getMinSeverity() != null) {
            pref.setMinSeverity(request.getMinSeverity());
        }
        if (request.getInAppEnabled() != null) {
            pref.setInAppEnabled(request.getInAppEnabled());
        }
        if (request.getEmailEnabled() != null) {
            pref.setEmailEnabled(request.getEmailEnabled());
        }
        if (request.getPushStreamEnabled() != null) {
            pref.setPushStreamEnabled(request.getPushStreamEnabled());
        }
        if (request.getCooldownSeconds() != null) {
            pref.setCooldownSeconds(request.getCooldownSeconds());
        }
        if (request.getPortfolioOnly() != null) {
            pref.setPortfolioOnly(request.getPortfolioOnly());
        }

        MarketEventPreference saved = preferenceRepository.save(pref);
        auditLogger.info("ACTION=MARKET_EVENT_PREF_UPDATED | userId='{}' | minSeverity={} | emailEnabled={}",
                normalizedUser, saved.getMinSeverity(), saved.isEmailEnabled());
        return toPreferenceResponse(saved);
    }

    @Override
    public SseEmitter subscribe(String userId) {
        String normalizedUser = requireUserId(userId);
        registeredUsers.add(normalizedUser);

        SseEmitter emitter = new SseEmitter(30L * 60L * 1000L);
        CopyOnWriteArrayList<SseEmitter> list = emittersByUser.computeIfAbsent(
                normalizedUser, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        emitter.onCompletion(() -> list.remove(emitter));
        emitter.onTimeout(() -> list.remove(emitter));
        emitter.onError(ex -> list.remove(emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("Subscribed to US12 market events for " + normalizedUser));

            MarketEventDashboardResponse snapshot = getDashboard(normalizedUser, null, null, null, null);
            emitter.send(SseEmitter.event()
                    .name("initial-events")
                    .data(snapshot));
        } catch (Exception ex) {
            list.remove(emitter);
        }
        return emitter;
    }

    @Override
    @Transactional
    public List<MarketEventResponse> triggerDemoSignals(String userId) {
        String normalizedUser = requireUserId(userId);
        registeredUsers.add(normalizedUser);
        holdingsCache.remove(normalizedUser);

        List<HoldingInfo> holdings = getCachedHoldings(normalizedUser);
        String primaryTicker = !holdings.isEmpty() && holdings.get(0).tickerSymbol() != null
                ? holdings.get(0).tickerSymbol().toUpperCase()
                : "RELIANCE";
        BigDecimal basePrice = !holdings.isEmpty() && holdings.get(0).buyPrice() != null
                && holdings.get(0).buyPrice().compareTo(BigDecimal.ZERO) > 0
                ? holdings.get(0).buyPrice()
                : new BigDecimal("1280.00");

        LocalDateTime baseTime = LocalDateTime.now().minusSeconds(40);
        // Feed stable baseline ticks first, then trigger an unusual price surge, volume spike & volatility swing
        windowsByTicker.remove(primaryTicker);
        evaluateAndPersistTick(new StockPriceEvent(primaryTicker, basePrice, 100_000L, baseTime), true);
        evaluateAndPersistTick(new StockPriceEvent(primaryTicker, basePrice.multiply(new BigDecimal("1.001")), 105_000L, baseTime.plusSeconds(10)), true);
        evaluateAndPersistTick(new StockPriceEvent(primaryTicker, basePrice.multiply(new BigDecimal("0.999")), 98_000L, baseTime.plusSeconds(20)), true);

        List<MarketEventResponse> detected = new ArrayList<>();
        detected.addAll(evaluateAndPersistTick(
                new StockPriceEvent(primaryTicker, basePrice.multiply(new BigDecimal("1.006")), 110_000L, baseTime.plusSeconds(28)),
                true).getEvents());
        detected.addAll(evaluateAndPersistTick(
                new StockPriceEvent(primaryTicker, basePrice.multiply(new BigDecimal("0.985")), 265_000L, baseTime.plusSeconds(35)),
                true).getEvents());

        return detected;
    }

    @Scheduled(fixedRate = 25000)
    public void sendSseHeartbeats() {
        if (emittersByUser.isEmpty()) {
            return;
        }
        for (CopyOnWriteArrayList<SseEmitter> subscribers : emittersByUser.values()) {
            for (SseEmitter emitter : subscribers) {
                try {
                    emitter.send(SseEmitter.event().name("heartbeat").data("ping"));
                } catch (Exception ex) {
                    subscribers.remove(emitter);
                }
            }
        }
    }

    private void broadcastToSubscribers(String userId, MarketEventResponse eventResponse) {
        CopyOnWriteArrayList<SseEmitter> subscribers = emittersByUser.get(userId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("market-event").data(eventResponse));
            } catch (Exception ex) {
                subscribers.remove(emitter);
            }
        }
    }

    private MarketEventPreference getOrDefaultPreference(String normalizedUser) {
        return preferenceRepository.findByUserId(normalizedUser)
                .orElseGet(() -> {
                    MarketEventPreference p = new MarketEventPreference(normalizedUser);
                    p.setCooldownSeconds(props.getDefaultCooldownSeconds());
                    return p;
                });
    }

    private MarketEventResponse toResponse(MarketEvent entity) {
        MarketEventResponse r = new MarketEventResponse();
        r.setId(entity.getId());
        r.setEventKey(entity.getEventKey());
        r.setUserId(entity.getUserId());
        r.setTickerSymbol(entity.getTickerSymbol());
        r.setCompanyName(entity.getCompanyName());
        r.setStockId(entity.getStockId());
        r.setHoldingId(entity.getHoldingId());
        r.setPortfolioLinked(entity.isPortfolioLinked());
        r.setCategory(entity.getCategory());
        r.setCategoryLabel(entity.getCategory() != null ? entity.getCategory().getLabel() : null);
        r.setEventType(entity.getEventType());
        r.setSeverity(entity.getSeverity());
        r.setTitle(entity.getTitle());
        r.setDescription(entity.getDescription());
        r.setObservedValue(entity.getObservedValue());
        r.setBaselineValue(entity.getBaselineValue());
        r.setDeviationPercent(entity.getDeviationPercent());
        r.setMetricUnit(entity.getMetricUnit());
        r.setCurrentPrice(entity.getCurrentPrice());
        r.setVolume(entity.getVolume());
        r.setStatus(entity.getStatus());
        r.setRead(entity.getStatus() == MarketEventStatus.READ || entity.getStatus() == MarketEventStatus.ACKNOWLEDGED);
        r.setAcknowledged(entity.getStatus() == MarketEventStatus.ACKNOWLEDGED);
        r.setInAppNotified(entity.isInAppNotified());
        r.setEmailSent(entity.isEmailSent());
        r.setNotificationStatus(entity.getNotificationStatus());
        r.setDetectedAt(entity.getDetectedAt());
        r.setDisplayTimestamp(entity.getDetectedAt() != null ? entity.getDetectedAt().format(DISPLAY_TIME_FORMAT) : null);
        r.setReadAt(entity.getReadAt());
        r.setAcknowledgedAt(entity.getAcknowledgedAt());
        return r;
    }

    private MarketEventPreferenceResponse toPreferenceResponse(MarketEventPreference p) {
        MarketEventPreferenceResponse r = new MarketEventPreferenceResponse();
        r.setUserId(p.getUserId());
        r.setPriceMovementEnabled(p.isPriceMovementEnabled());
        r.setVolumeSpikeEnabled(p.isVolumeSpikeEnabled());
        r.setVolatilityEnabled(p.isVolatilityEnabled());
        r.setMinSeverity(p.getMinSeverity());
        r.setInAppEnabled(p.isInAppEnabled());
        r.setEmailEnabled(p.isEmailEnabled());
        r.setPushStreamEnabled(p.isPushStreamEnabled());
        r.setCooldownSeconds(p.getCooldownSeconds());
        r.setPortfolioOnly(p.isPortfolioOnly());
        r.setUpdatedAt(p.getUpdatedAt());
        return r;
    }

    private String requireUserId(String userId) {
        String normalized = ThresholdHelper.normalizeUserId(userId);
        if (normalized == null || normalized.isBlank()) {
            throw new InvalidThresholdException("User ID must not be blank.");
        }
        return normalized;
    }

    private record DetectedSignal(
            MarketEventCategory category,
            MarketEventType eventType,
            EventSeverity severity,
            String title,
            String description,
            BigDecimal observedValue,
            BigDecimal baselineValue,
            BigDecimal deviationPercent,
            String metricUnit) {}

    private record CachedHoldings(List<HoldingInfo> holdings, LocalDateTime fetchedAt) {}

    private static final class TickerWindow {
        private final Deque<BigDecimal> prices = new ArrayDeque<>();
        private final Deque<Long> volumes = new ArrayDeque<>();
        private LocalDateTime lastTimestamp;

        void append(BigDecimal price, Long volume, LocalDateTime timestamp, int maxWindow) {
            prices.addLast(price);
            while (prices.size() > maxWindow) {
                prices.removeFirst();
            }
            if (volume != null && volume > 0) {
                volumes.addLast(volume);
                while (volumes.size() > maxWindow) {
                    volumes.removeFirst();
                }
            }
            lastTimestamp = timestamp;
        }

        BigDecimal meanPrice() {
            if (prices.isEmpty()) {
                return BigDecimal.ZERO;
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal p : prices) {
                sum = sum.add(p);
            }
            return sum.divide(BigDecimal.valueOf(prices.size()), 6, RoundingMode.HALF_UP);
        }

        BigDecimal meanVolume() {
            if (volumes.isEmpty()) {
                return BigDecimal.ZERO;
            }
            double avg = volumes.stream().mapToLong(Long::longValue).average().orElse(0.0);
            return BigDecimal.valueOf(avg).setScale(4, RoundingMode.HALF_UP);
        }

        BigDecimal computeCurrentReturnStdDev() {
            return computeReturnStdDev(new ArrayList<>(prices));
        }

        BigDecimal computeReturnStdDevWithCandidate(BigDecimal candidatePrice) {
            List<BigDecimal> list = new ArrayList<>(prices);
            list.add(candidatePrice);
            return computeReturnStdDev(list);
        }

        private BigDecimal computeReturnStdDev(List<BigDecimal> series) {
            if (series.size() < 3) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            List<Double> returns = new ArrayList<>(series.size() - 1);
            for (int i = 1; i < series.size(); i++) {
                BigDecimal prev = series.get(i - 1);
                BigDecimal curr = series.get(i);
                if (prev.compareTo(BigDecimal.ZERO) > 0) {
                    double pct = curr.subtract(prev)
                            .divide(prev, 6, RoundingMode.HALF_UP)
                            .multiply(HUNDRED)
                            .doubleValue();
                    returns.add(pct);
                }
            }
            if (returns.size() < 2) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            double mean = returns.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            double variance = returns.stream()
                    .mapToDouble(r -> (r - mean) * (r - mean))
                    .sum() / (returns.size() - 1);
            return BigDecimal.valueOf(Math.sqrt(variance)).setScale(2, RoundingMode.HALF_UP);
        }
    }
}
