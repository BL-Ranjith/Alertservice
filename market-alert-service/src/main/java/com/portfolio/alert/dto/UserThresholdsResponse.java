package com.portfolio.alert.dto;

import java.util.List;

public class UserThresholdsResponse {

    private String message;
    private String userId;
    private int count;
    private List<ThresholdResponse> thresholds;

    public UserThresholdsResponse() {
    }

    public UserThresholdsResponse(String message, String userId, int count, List<ThresholdResponse> thresholds) {
        this.message = message;
        this.userId = userId;
        this.count = count;
        this.thresholds = thresholds;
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

    public List<ThresholdResponse> getThresholds() {
        return thresholds;
    }

    public void setThresholds(List<ThresholdResponse> thresholds) {
        this.thresholds = thresholds;
    }
}
