package com.portfolio.alert.service;

import com.portfolio.alert.dto.*;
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
import java.util.Collections;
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
                "user123@example.com",
                10L,
                "RELIANCE",
                new BigDecimal("10.00"),
                new BigDecimal("-5.00"),
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("US8: Successfully set both thresholds with both alert flags enabled")
    void setThreshold_BothProvided_Success() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                10L,
                "reliance",
                new BigDecimal("10.00"),
                new BigDecimal("-5.00")
        );

        when(thresholdRepository.existsByUserIdAndStockId("user123@example.com", 10L)).thenReturn(false);
        when(thresholdRepository.save(any(AlertThreshold.class))).thenReturn(sampleThreshold);

        ThresholdResponse response = thresholdService.setThreshold(request);

        assertNotNull(response);
        assertTrue(response.getMessage().contains("Threshold created successfully"));
        assertTrue(response.getMessage().contains("+10.00% (alert enabled)"));
        assertTrue(response.getMessage().contains("-5.00% (alert enabled)"));
        assertEquals("user123@example.com", response.getUserId());
        assertEquals(10L, response.getStockId());
        assertEquals("RELIANCE", response.getTickerSymbol());
        assertEquals(new BigDecimal("10.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-5.00"), response.getLowerThresholdPercent());
        assertTrue(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());

        verify(thresholdRepository, times(1)).save(any(AlertThreshold.class));
    }

    @Test
    @DisplayName("US8: POST with only upper threshold defaults lower to 0.00 and disables lower alert")
    void setThreshold_OnlyUpper_DefaultsLowerZero() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                10L,
                "RELIANCE",
                new BigDecimal("10.00"),
                null
        );

        when(thresholdRepository.existsByUserIdAndStockId("user123@example.com", 10L)).thenReturn(false);
        when(thresholdRepository.save(any(AlertThreshold.class))).thenAnswer(inv -> inv.getArgument(0));

        ThresholdResponse response = thresholdService.setThreshold(request);

        assertEquals(new BigDecimal("10.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("0.00"), response.getLowerThresholdPercent());
        assertTrue(response.isUpperAlertEnabled());
        assertFalse(response.isLowerAlertEnabled());
        assertTrue(response.getMessage().contains("Threshold created successfully"));
        assertTrue(response.getMessage().contains("lower=0.00% (not set - no alert)"));
    }

    @Test
    @DisplayName("US8: POST with unsigned lower (e.g. 8) converts lower to -8.00 and defaults upper to 0.00")
    void setThreshold_OnlyLower_DefaultsUpperZero() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                10L,
                "RELIANCE",
                null,
                new BigDecimal("8.00")
        );

        when(thresholdRepository.existsByUserIdAndStockId("user123@example.com", 10L)).thenReturn(false);
        when(thresholdRepository.save(any(AlertThreshold.class))).thenAnswer(inv -> inv.getArgument(0));

        ThresholdResponse response = thresholdService.setThreshold(request);

        assertEquals(new BigDecimal("0.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-8.00"), response.getLowerThresholdPercent());
        assertFalse(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());
        assertTrue(response.getMessage().contains("Threshold created successfully"));
        assertTrue(response.getMessage().contains("upper=0.00% (not set - no alert)"));
    }

    @Test
    @DisplayName("US8: POST with neither upper nor lower (both null or both 0.00) rejects save")
    void setThreshold_NeitherSet_ThrowsException() {
        CreateThresholdRequest bothNull = new CreateThresholdRequest(
                "user123@example.com", 10L, "RELIANCE", null, null);
        assertThrows(InvalidThresholdException.class, () -> thresholdService.setThreshold(bothNull));

        CreateThresholdRequest bothZero = new CreateThresholdRequest(
                "user123@example.com", 10L, "RELIANCE", BigDecimal.ZERO, BigDecimal.ZERO);
        assertThrows(InvalidThresholdException.class, () -> thresholdService.setThreshold(bothZero));

        verify(thresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("US8: Throw DuplicateThresholdException when threshold already exists")
    void setThreshold_Duplicate_ThrowsException() {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                10L,
                "RELIANCE",
                new BigDecimal("5.00"),
                new BigDecimal("-3.00")
        );

        when(thresholdRepository.existsByUserIdAndStockId("user123@example.com", 10L)).thenReturn(true);

        assertThrows(DuplicateThresholdException.class, () -> thresholdService.setThreshold(request));
        verify(thresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("US8: PUT updating only upper threshold keeps existing negative lower and saves")
    void updateThreshold_OnlyUpper_Success() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(
                new BigDecimal("15.00"),
                null
        );

        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 10L))
                .thenReturn(Optional.of(sampleThreshold));
        when(thresholdRepository.save(any(AlertThreshold.class))).thenAnswer(inv -> inv.getArgument(0));

        ThresholdResponse response = thresholdService.updateThreshold("user123@example.com", 10L, updateRequest);

        assertEquals(new BigDecimal("15.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-5.00"), response.getLowerThresholdPercent());
        assertTrue(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());
        assertTrue(response.getMessage().contains("Threshold updated successfully"));
        verify(thresholdRepository, times(1)).save(sampleThreshold);
    }

    @Test
    @DisplayName("US8: PUT updating only lower threshold keeps existing positive upper and saves")
    void updateThreshold_OnlyLower_Success() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(
                null,
                new BigDecimal("-7.00")
        );

        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 10L))
                .thenReturn(Optional.of(sampleThreshold));
        when(thresholdRepository.save(any(AlertThreshold.class))).thenAnswer(inv -> inv.getArgument(0));

        ThresholdResponse response = thresholdService.updateThreshold("user123@example.com", 10L, updateRequest);

        assertEquals(new BigDecimal("10.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-7.00"), response.getLowerThresholdPercent());
        assertTrue(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());
        assertTrue(response.getMessage().contains("Threshold updated successfully"));
        verify(thresholdRepository, times(1)).save(sampleThreshold);
    }

    @Test
    @DisplayName("US8: PUT setting upper threshold to 0.00 disables upper alert")
    void updateThreshold_SetUpperZero_DisablesUpperAlert() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(
                BigDecimal.ZERO,
                null
        );

        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 10L))
                .thenReturn(Optional.of(sampleThreshold));
        when(thresholdRepository.save(any(AlertThreshold.class))).thenAnswer(inv -> inv.getArgument(0));

        ThresholdResponse response = thresholdService.updateThreshold("user123@example.com", 10L, updateRequest);

        assertEquals(new BigDecimal("0.00"), response.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-5.00"), response.getLowerThresholdPercent());
        assertFalse(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());
        assertTrue(response.getMessage().contains("upper=0.00% (not set - no alert)"));
    }

    @Test
    @DisplayName("US8: PUT with both null throws InvalidThresholdException")
    void updateThreshold_BothNull_ThrowsException() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(null, null);

        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 10L))
                .thenReturn(Optional.of(sampleThreshold));

        assertThrows(InvalidThresholdException.class,
                () -> thresholdService.updateThreshold("user123@example.com", 10L, updateRequest));
        verify(thresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("US8: Throw ResourceNotFoundException when updating non-existent threshold")
    void updateThreshold_NotFound_ThrowsException() {
        UpdateThresholdRequest updateRequest = new UpdateThresholdRequest(
                new BigDecimal("7.50"),
                new BigDecimal("-4.00")
        );

        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 999L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> thresholdService.updateThreshold("user123@example.com", 999L, updateRequest));
        verify(thresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("US8: Fetch thresholds for a user returns UserThresholdsResponse with message")
    void getThresholdsByUser_Success() {
        when(thresholdRepository.findByUserId("user123@example.com")).thenReturn(List.of(sampleThreshold));

        UserThresholdsResponse result = thresholdService.getThresholdsByUser("user123@example.com");

        assertEquals(1, result.getCount());
        assertTrue(result.getMessage().contains("Retrieved 1 threshold(s)"));
        assertEquals("RELIANCE", result.getThresholds().get(0).getTickerSymbol());
        assertTrue(result.getThresholds().get(0).isUpperAlertEnabled());
        assertTrue(result.getThresholds().get(0).isLowerAlertEnabled());
    }

    @Test
    @DisplayName("US8: Fetch thresholds for user with none configured returns empty message")
    void getThresholdsByUser_Empty() {
        when(thresholdRepository.findByUserId("user123@example.com")).thenReturn(Collections.emptyList());

        UserThresholdsResponse result = thresholdService.getThresholdsByUser("user123@example.com");

        assertEquals(0, result.getCount());
        assertTrue(result.getMessage().contains("No thresholds found"));
    }

    @Test
    @DisplayName("US8: Fetch threshold for a specific user and stockId")
    void getThresholdByUserAndStock_Success() {
        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 10L))
                .thenReturn(Optional.of(sampleThreshold));

        ThresholdResponse response = thresholdService.getThresholdByUserAndStock("user123@example.com", 10L);

        assertNotNull(response);
        assertTrue(response.getMessage().contains("Threshold retrieved successfully"));
        assertEquals(10L, response.getStockId());
        assertEquals("RELIANCE", response.getTickerSymbol());
        assertTrue(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());
    }

    @Test
    @DisplayName("US8: Throw ResourceNotFoundException when fetching non-existent threshold")
    void getThresholdByUserAndStock_NotFound_ThrowsException() {
        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 999L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> thresholdService.getThresholdByUserAndStock("user123@example.com", 999L));
    }

    @Test
    @DisplayName("US8: Delete threshold returns confirmation response")
    void deleteThreshold_Success() {
        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 10L))
                .thenReturn(Optional.of(sampleThreshold));

        DeleteThresholdResponse response = thresholdService.deleteThreshold("user123@example.com", 10L);

        assertTrue(response.getMessage().contains("Threshold deleted successfully"));
        assertEquals(1L, response.getDeletedThresholdId());
        assertEquals(10L, response.getStockId());
        verify(thresholdRepository, times(1)).delete(sampleThreshold);
    }

    @Test
    @DisplayName("US8: Throw ResourceNotFoundException when deleting non-existent threshold")
    void deleteThreshold_NotFound_ThrowsException() {
        when(thresholdRepository.findByUserIdAndStockId("user123@example.com", 999L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> thresholdService.deleteThreshold("user123@example.com", 999L));
        verify(thresholdRepository, never()).delete(any());
    }
}
