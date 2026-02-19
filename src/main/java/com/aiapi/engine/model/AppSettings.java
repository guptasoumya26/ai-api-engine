package com.aiapi.engine.model;

public class AppSettings {
    private String openAiApiKey    = "";
    private String openAiModel     = "gpt-4o";
    private String theme           = "dark";
    private int    requestTimeout  = 30000;
    private boolean relaxedSslValidation = true;

    public AppSettings() {}

    public String getOpenAiApiKey() { return openAiApiKey; }
    public void   setOpenAiApiKey(String openAiApiKey) { this.openAiApiKey = openAiApiKey; }

    public String getOpenAiModel() { return openAiModel; }
    public void   setOpenAiModel(String openAiModel) { this.openAiModel = openAiModel; }

    public String getTheme() { return theme; }
    public void   setTheme(String theme) { this.theme = theme; }

    public int  getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(int requestTimeout) { this.requestTimeout = requestTimeout; }

    public boolean isRelaxedSslValidation() { return relaxedSslValidation; }
    public void    setRelaxedSslValidation(boolean relaxedSslValidation) {
        this.relaxedSslValidation = relaxedSslValidation;
    }
}
