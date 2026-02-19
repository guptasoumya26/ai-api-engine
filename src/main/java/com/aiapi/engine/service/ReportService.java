package com.aiapi.engine.service;

import com.aiapi.engine.model.ExecutionReport;

import java.util.List;

public class ReportService {

    private final StorageService storageService;

    public ReportService(StorageService storageService) {
        this.storageService = storageService;
    }

    public void saveReport(ExecutionReport report) {
        storageService.saveReport(report);
    }

    public List<ExecutionReport> getReports() {
        return storageService.loadReports();
    }
}
