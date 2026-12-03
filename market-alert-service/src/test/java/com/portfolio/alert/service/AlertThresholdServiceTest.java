package com.portfolio.alert.service;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.dto.UpdateThresholdRequest;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.exception.DuplicateThresholdException;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.mapper.ThresholdMapper;
import com.portfolio.alert.repository.AlertThresholdRepository;
import com.portfolio.alert.validator.ThresholdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlertThresholdServiceTest {

    @Mock
    private AlertThresholdRepository thresholdRepository;

    @Spy
    private ThresholdValidator thresholdValidator = new ThresholdValidator();

    @Spy
    private ThresholdMapper thresholdMapper = new ThresholdMapper();

    private AlertThresholdServiceImpl thresholdService;

    private AlertThreshold sampleThreshold;

    @BeforeEach
    void setUp() {
        thresholdService = new AlertThresholdServiceImpl(
                thresholdRepository,
                thresholdValidator,
                thresholdMapper
        );

        sampleThreshold = new AlertThreshold(
                1L,
                "user123",
                "RELIANCE",
                new BigDecimal("5.00"),
                new BigDecimal("-3.00"),
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("US8: Successfully set new alert threshold in % and save to database")
    void setThreshold_Success() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
                "RELIANCE",
                new BigDecimal("5.00"),
                new BigDecimal("-3.00")
        );

        when(thresholdRepository.existsByUserIdAndStockSymbol("user123", "RELIANCE")).thenReturn(false);
        when(thresholdRepository.save(any(AlertThreshold.class))).thenReturn(sampleThreshold);

        ThresholdResponse response = thresholdService.setThreshold(request);

        assertNotNull(response);
        assertEquals("user123", response.getUserId());
        assertEquals("RELIANCE", response.getStockSymbol());
        assertEquals(new BigDecimal("5.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-3.00"), response.getLowerThresholdPercent());

        verify(thresholdRepository, times(1)).save(any(AlertThreshold.class));
    }

    @Test
    @DisplayName("US8: Throw DuplicateThresholdException when threshold already exists")
    void setThreshold_Duplicate_ThrowsException() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
                "RELIANCE",
                new BigDecimal("5.00"),
                new BigDecimal("-3.00")
        );

        when(thresholdRepository.existsByUserIdAndStockSymbol("user123", "RELIANCE")).thenReturn(true);

        assertThrows(DuplicateThresholdException.class, () -> thresholdService.setThreshold(request));
        verify(thresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("US8: Successfully update existing alert threshold in database")
    void updateThreshold_Success() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(
                new BigDecimal("7.50"),
                new BigDecimal("-4.00")
        );

        when(thresholdRepository.findByUserIdAndStockSymbol("user123", "RELIANCE"))
                .thenReturn(Optional.of(sampleThreshold));
        when(thresholdRepository.save(any(AlertThreshold.class))).thenReturn(sampleThreshold);

        ThresholdResponse response = thresholdService.updateThreshold("user123", "RELIANCE", updateRequest);

        assertNotNull(response);
        verify(thresholdRepository, times(1)).save(sampleThreshold);
    }

    @Test
    @DisplayName("US8: Throw ResourceNotFoundException when updating non-existent threshold")
    void updateThreshold_NotFound_ThrowsException() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(
                new BigDecimal("7.50"),
                new BigDecimal("-4.00")
        );

        when(thresholdRepository.findByUserIdAndStockSymbol("user123", "UNKNOWN"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> thresholdService.updateThreshold("user123", "UNKNOWN", updateRequest));
        verify(thresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("US8: Throw InvalidThresholdException when upper threshold is not positive")
    void setThreshold_InvalidUpper_ThrowsException() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
                "RELIANCE",
                new BigDecimal("-1.00"),
                new BigDecimal("-3.00")
        );

        assertThrows(InvalidThresholdException.class, () -> thresholdService.setThreshold(request));
    }

    @Test
    @DisplayName("US8: Throw InvalidThresholdException when lower threshold is not negative")
    void setThreshold_InvalidLower_ThrowsException() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
                "RELIANCE",
                new BigDecimal("5.00"),
                new BigDecimal("2.00")
        );

        assertThrows(InvalidThresholdException.class, () -> thresholdService.setThreshold(request));
    }

    @Test
    @DisplayName("US8: Fetch thresholds for a user")
    void getThresholdsByUser_Success() {
        when(thresholdRepository.findByUserId("user123")).thenReturn(List.of(sampleThreshold));

        List<ThresholdResponse> result = thresholdService.getThresholdsByUser("user123");

        assertEquals(1, result.size());
        assertEquals("RELIANCE", result.get(0).getStockSymbol());
    }

    @Test
    @DisplayName("US8: Fetch threshold for a specific user and stock")
    void getThresholdByUserAndStock_Success() {
        when(thresholdRepository.findByUserIdAndStockSymbol("user123", "RELIANCE"))
                .thenReturn(Optional.of(sampleThreshold));

        ThresholdResponse response = thresholdService.getThresholdByUserAndStock("user123", "RELIANCE");

        assertNotNull(response);
        assertEquals("RELIANCE", response.getStockSymbol());
    }

    @Test
    @DisplayName("US8: Delete threshold from database")
    void deleteThreshold_Success() {
        when(thresholdRepository.findByUserIdAndStockSymbol("user123", "RELIANCE"))
                .thenReturn(Optional.of(sampleThreshold));

        thresholdService.deleteThreshold("user123", "RELIANCE");

        verify(thresholdRepository, times(1)).delete(sampleThreshold);
    }
}
