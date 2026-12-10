package com.portfolio.alert.dto;

import java.util.List;

/**
 * Wrapper DTO returning all triggered alert rows for a user.
 */
public class UserAlertHistoryResponse {

    private String message;
    private String userId;
    private int count;
    private List<AlertHistoryResponse> alerts;

    public UserAlertHistoryResponse() {
    }

    public UserAlertHistoryResponse(String message, String userId, int count, List<AlertHistoryResponse> alerts) {
        this.message = message;
        this.userId = userId;
        this.count = count;
        this.alerts = alerts;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public List<AlertHistoryResponse> getAlerts() {
        return alerts;
    }

    public void setAlerts(List<AlertHistoryResponse> alerts) {
        this.alerts = alerts;
    }
}
