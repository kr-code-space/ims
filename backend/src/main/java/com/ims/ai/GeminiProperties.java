package com.ims.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@ConfigurationProperties(prefix = "ims.ai.gemini")
public class GeminiProperties {
    private static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    private static final int DEFAULT_TIMEOUT_MS = 20000;

    private String apiKey = "";
    private String model = DEFAULT_MODEL;
    private int timeoutMs = DEFAULT_TIMEOUT_MS;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public boolean isConfigured() {
        return StringUtils.hasText(apiKey) && StringUtils.hasText(getResolvedModel());
    }

    public String getResolvedModel() {
        return StringUtils.hasText(model) ? model.trim() : DEFAULT_MODEL;
    }

    public int getResolvedTimeoutMs() {
        return timeoutMs > 0 ? timeoutMs : DEFAULT_TIMEOUT_MS;
    }

    @Override
    public String toString() {
        return "GeminiProperties{configured=" + isConfigured()
                + ", model='" + getResolvedModel() + "'"
                + ", timeoutMs=" + getResolvedTimeoutMs() + "}";
    }
}
