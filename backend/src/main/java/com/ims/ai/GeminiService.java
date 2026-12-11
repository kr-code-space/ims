package com.ims.ai;

import com.google.genai.Client;
import com.google.genai.errors.ApiException;
import com.google.genai.errors.GenAiIOException;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.Part;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeoutException;

@Service
public class GeminiService {
    private static final Logger logger = LoggerFactory.getLogger(GeminiService.class);
    private static final int MAX_PROMPT_LENGTH = 1000;

    @FunctionalInterface
    interface ModelInvoker {
        String generateText(String apiKey, String model, String systemInstruction, String userContent, int timeoutMs);
    }

    private final GeminiProperties properties;
    private final ModelInvoker modelInvoker;

    private volatile Client cachedClient;
    private String cachedApiKey;
    private int cachedTimeoutMs;

    @Autowired
    public GeminiService(GeminiProperties properties) {
        this.properties = properties;
        this.modelInvoker = this::invokeSdk;
    }

    GeminiService(GeminiProperties properties, ModelInvoker modelInvoker) {
        this.properties = properties;
        this.modelInvoker = modelInvoker;
    }

    public GeminiDtos.StatusResponse status() {
        return new GeminiDtos.StatusResponse(properties.isConfigured(), properties.getResolvedModel());
    }

    public GeminiDtos.GenerateResponse generateStandaloneText(String rawPrompt) {
        String prompt = validatePrompt(rawPrompt, "Prompt");
        String reply = executeModelCall(null, prompt);
        return new GeminiDtos.GenerateResponse(properties.getResolvedModel(), reply);
    }

    public GeminiDtos.AssistantAskResponse generateGroundedResponse(
            String rawQuestion,
            String systemInstruction,
            AdminAssistantContextService.ContextPayload context
    ) {
        String question = validatePrompt(rawQuestion, "Question");
        String userContent = "INSTITUTIONAL_SNAPSHOT:\n"
                + context.serializedSnapshot()
                + "\n\nADMIN_QUESTION:\n"
                + question;

        String answer = executeModelCall(systemInstruction, userContent);
        return new GeminiDtos.AssistantAskResponse(properties.getResolvedModel(), answer, context.dataSources());
    }

    private String validatePrompt(String rawInput, String fieldLabel) {
        if (!properties.isConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Gemini AI integration is not configured on the server"
            );
        }

        if (!StringUtils.hasText(rawInput)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldLabel + " must not be blank");
        }
        String trimmed = rawInput.trim();
        if (trimmed.length() > MAX_PROMPT_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldLabel + " must not exceed " + MAX_PROMPT_LENGTH + " characters"
            );
        }
        return trimmed;
    }

    private String executeModelCall(String systemInstruction, String userContent) {
        String model = properties.getResolvedModel();
        int timeoutMs = properties.getResolvedTimeoutMs();

        try {
            String output = modelInvoker.generateText(
                    properties.getApiKey(),
                    model,
                    systemInstruction,
                    userContent,
                    timeoutMs
            );
            if (!StringUtils.hasText(output)) {
                logger.warn("Gemini upstream returned an empty response body for model {}", model);
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Gemini AI returned an empty response"
                );
            }
            return output.trim();
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (ApiException ex) {
            throw mapApiException(ex);
        } catch (GenAiIOException ex) {
            throw mapIoOrTimeout(ex);
        } catch (RuntimeException ex) {
            if (hasTimeoutCause(ex)) {
                logger.warn("Gemini request timed out after {} ms", timeoutMs);
                throw new ResponseStatusException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "Gemini AI request timed out. Please try again."
                );
            }
            logger.warn("Gemini request failed due to an unexpected upstream error");
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Gemini AI request failed. Please try again later."
            );
        }
    }

    private String invokeSdk(String apiKey, String model, String systemInstruction, String userContent, int timeoutMs) {
        Client client = getOrCreateClient(apiKey, timeoutMs);
        GenerateContentConfig config = null;
        if (StringUtils.hasText(systemInstruction)) {
            config = GenerateContentConfig.builder()
                    .systemInstruction(Content.fromParts(Part.fromText(systemInstruction)))
                    .temperature(0.2f)
                    .build();
        }
        GenerateContentResponse response = client.models.generateContent(model, userContent, config);
        return response == null ? null : response.text();
    }

    private synchronized Client getOrCreateClient(String apiKey, int timeoutMs) {
        if (cachedClient != null
                && apiKey.equals(cachedApiKey)
                && timeoutMs == cachedTimeoutMs) {
            return cachedClient;
        }
        if (cachedClient != null) {
            closeQuietly(cachedClient);
        }
        HttpOptions httpOptions = HttpOptions.builder()
                .timeout(timeoutMs)
                .build();
        cachedClient = Client.builder()
                .apiKey(apiKey)
                .httpOptions(httpOptions)
                .build();
        cachedApiKey = apiKey;
        cachedTimeoutMs = timeoutMs;
        return cachedClient;
    }

    @PreDestroy
    public synchronized void shutdown() {
        if (cachedClient != null) {
            closeQuietly(cachedClient);
            cachedClient = null;
        }
    }

    private ResponseStatusException mapApiException(ApiException ex) {
        int code = ex.code();
        if (code == 429) {
            logger.warn("Gemini API rate limit exceeded (HTTP 429)");
            return new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Gemini AI rate limit exceeded. Please try again shortly."
            );
        }
        if (code == 408 || code == 504 || hasTimeoutCause(ex)) {
            logger.warn("Gemini API request timed out (HTTP {})", code);
            return new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Gemini AI request timed out. Please try again."
            );
        }
        if (code == 401 || code == 403) {
            logger.warn("Gemini API rejected authentication or authorization (HTTP {})", code);
            return new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Gemini AI authentication failed. Check server GEMINI_API_KEY configuration."
            );
        }
        if (code == 404) {
            logger.warn("Gemini API rejected request (HTTP 404): configured model unavailable or not found");
            return new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Configured Gemini model is unavailable or not found. Verify server GEMINI_MODEL configuration."
            );
        }
        if (code >= 400 && code < 500) {
            logger.warn("Gemini API rejected request (HTTP {})", code);
            return new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Gemini AI request was rejected. Verify server GEMINI_MODEL configuration."
            );
        }
        logger.warn("Gemini API service unavailable (HTTP {})", code);
        return new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Gemini AI service is temporarily unavailable."
        );
    }

    private ResponseStatusException mapIoOrTimeout(GenAiIOException ex) {
        if (hasTimeoutCause(ex)) {
            logger.warn("Gemini request timed out due to network I/O timeout");
            return new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Gemini AI request timed out. Please try again."
            );
        }
        logger.warn("Unable to reach Gemini AI service");
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Unable to reach the Gemini AI service."
        );
    }

    private boolean hasTimeoutCause(Throwable throwable) {
        Throwable cursor = throwable;
        int depth = 0;
        while (cursor != null && depth < 10) {
            if (cursor instanceof SocketTimeoutException
                    || cursor instanceof TimeoutException
                    || cursor instanceof InterruptedIOException) {
                return true;
            }
            cursor = cursor.getCause();
            depth++;
        }
        return false;
    }

    private void closeQuietly(Client client) {
        try {
            client.close();
        } catch (Exception ignored) {
            // ignore client close exceptions during shutdown or rebuild
        }
    }
}
