package com.aiapi.engine.model;

import java.util.ArrayList;
import java.util.List;

public class ExecutionReport {

    public enum ReportType { SINGLE, BATCH, CHAT }

    private String id;
    private String timestamp;
    private ReportType type;
    private List<ApiResponse> executions;
    private String chatContext;
    private int totalApis;
    private int successCount;
    private int failureCount;
    private long totalDurationMs;

    public ExecutionReport() {
        this.executions = new ArrayList<>();
    }

    public void addExecution(ApiResponse response) {
        executions.add(response);
        totalApis++;
        if (response.isSuccess()) successCount++;
        else failureCount++;
        totalDurationMs += response.getResponseTimeMs();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public ReportType getType() { return type; }
    public void setType(ReportType type) { this.type = type; }

    public List<ApiResponse> getExecutions() { return executions; }
    public void setExecutions(List<ApiResponse> executions) { this.executions = executions; }

    public String getChatContext() { return chatContext; }
    public void setChatContext(String chatContext) { this.chatContext = chatContext; }

    public int getTotalApis() { return totalApis; }
    public void setTotalApis(int totalApis) { this.totalApis = totalApis; }

    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }

    public int getFailureCount() { return failureCount; }
    public void setFailureCount(int failureCount) { this.failureCount = failureCount; }

    public long getTotalDurationMs() { return totalDurationMs; }
    public void setTotalDurationMs(long totalDurationMs) { this.totalDurationMs = totalDurationMs; }
}
