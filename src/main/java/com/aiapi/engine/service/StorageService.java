package com.aiapi.engine.service;

import com.aiapi.engine.model.ApiRequest;
import com.aiapi.engine.model.AppSettings;
import com.aiapi.engine.model.ExecutionReport;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.*;
import java.util.*;

public class StorageService {

    private static final String APP_DIR   = ".aiapi-engine";
    private static final String APIS_FILE = "apis.json";
    private static final String SETTINGS_FILE = "settings.json";
    private static final String REPORTS_DIR   = "reports";

    private final Path baseDir;
    private final Gson gson;
    private AppSettings settings;
    private final Map<String, ApiRequest> apis = new LinkedHashMap<>();

    public StorageService() {
        gson = new GsonBuilder().setPrettyPrinting().create();
        baseDir = Paths.get(System.getProperty("user.home"), APP_DIR);
        init();
    }

    private void init() {
        try {
            Files.createDirectories(baseDir);
            Files.createDirectories(baseDir.resolve(REPORTS_DIR));
            loadSettings();
            loadApis();
        } catch (IOException e) {
            throw new RuntimeException("Failed to initialize storage: " + e.getMessage(), e);
        }
    }

    // ── Settings ─────────────────────────────────────────────────────────────

    private void loadSettings() {
        Path f = baseDir.resolve(SETTINGS_FILE);
        if (Files.exists(f)) {
            try {
                settings = gson.fromJson(Files.readString(f), AppSettings.class);
            } catch (IOException e) {
                settings = new AppSettings();
            }
        } else {
            settings = new AppSettings();
        }
    }

    public void saveSettings() {
        try {
            Files.writeString(baseDir.resolve(SETTINGS_FILE), gson.toJson(settings));
        } catch (IOException e) {
            throw new RuntimeException("Failed to save settings", e);
        }
    }

    public AppSettings getSettings() { return settings; }
    public void setSettings(AppSettings settings) { this.settings = settings; }

    // ── APIs ─────────────────────────────────────────────────────────────────

    private void loadApis() {
        Path f = baseDir.resolve(APIS_FILE);
        if (!Files.exists(f)) return;
        try {
            Type listType = new TypeToken<List<ApiRequest>>() {}.getType();
            List<ApiRequest> list = gson.fromJson(Files.readString(f), listType);
            if (list != null) list.forEach(a -> apis.put(a.getId(), a));
        } catch (IOException ignored) {}
    }

    public void saveApis() {
        try {
            Files.writeString(baseDir.resolve(APIS_FILE), gson.toJson(new ArrayList<>(apis.values())));
        } catch (IOException e) {
            throw new RuntimeException("Failed to save APIs", e);
        }
    }

    public void saveOrUpdateApi(ApiRequest api) {
        apis.put(api.getId(), api);
        saveApis();
    }

    public void deleteApi(String apiId) {
        apis.remove(apiId);
        saveApis();
    }

    public ApiRequest getApi(String apiId) { return apis.get(apiId); }

    public List<ApiRequest> getAllApis() { return new ArrayList<>(apis.values()); }

    // ── Reports ───────────────────────────────────────────────────────────────

    public void saveReport(ExecutionReport report) {
        try {
            String safe = report.getTimestamp().replace(":", "-").replace("T", "_");
            Path file = baseDir.resolve(REPORTS_DIR).resolve("report_" + safe + ".json");
            Files.writeString(file, gson.toJson(report));
        } catch (IOException e) {
            throw new RuntimeException("Failed to save report", e);
        }
    }

    public List<ExecutionReport> loadReports() {
        List<ExecutionReport> reports = new ArrayList<>();
        try {
            Path dir = baseDir.resolve(REPORTS_DIR);
            if (!Files.exists(dir)) return reports;
            Files.list(dir)
                 .filter(p -> p.toString().endsWith(".json"))
                 .sorted(Comparator.reverseOrder())
                 .forEach(p -> {
                     try {
                         reports.add(gson.fromJson(Files.readString(p), ExecutionReport.class));
                     } catch (IOException ignored) {}
                 });
        } catch (IOException ignored) {}
        return reports;
    }
}
