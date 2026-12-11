package com.ims.ai;

import com.google.genai.errors.ApiException;
import com.google.genai.errors.ClientException;
import com.google.genai.errors.GenAiIOException;
import com.ims.controller.AdminAiController;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GeminiServiceTest {

    @Test
    void statusReportsStateAndDoesNotExposeApiKey() {
        GeminiProperties properties = new GeminiProperties();
        properties.setApiKey("secret-test-key");
        properties.setModel("");

        GeminiService service = new GeminiService(properties, mock(GeminiService.ModelInvoker.class));
        GeminiDtos.StatusResponse status = service.status();

        assertTrue(status.configured());
        assertEquals("gemini-3.5-flash-lite", status.model());
        assertFalse(properties.toString().contains("secret-test-key"));
    }

    @Test
    void rejectsRequestsWith503WhenApiKeyMissing() {
        GeminiProperties properties = new GeminiProperties();
        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        GeminiService service = new GeminiService(properties, invoker);

        assertFalse(service.status().configured());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.generateStandaloneText("Hello Gemini")
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        verify(invoker, never()).generateText(anyString(), anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void rejectsBlankOrOversizedPromptWithoutCallingInvoker() {
        GeminiProperties properties = configuredProperties();
        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        GeminiService service = new GeminiService(properties, invoker);

        ResponseStatusException blankErr = assertThrows(
                ResponseStatusException.class,
                () -> service.generateStandaloneText("   ")
        );
        assertEquals(HttpStatus.BAD_REQUEST, blankErr.getStatusCode());

        String oversized = "a".repeat(1001);
        ResponseStatusException lengthErr = assertThrows(
                ResponseStatusException.class,
                () -> service.generateStandaloneText(oversized)
        );
        assertEquals(HttpStatus.BAD_REQUEST, lengthErr.getStatusCode());

        verify(invoker, never()).generateText(anyString(), anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void generatesTextUsingOverriddenModelAndTimeout() {
        GeminiProperties properties = configuredProperties();
        properties.setModel("gemini-2.5-flash-lite");
        properties.setTimeoutMs(15000);

        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        when(invoker.generateText("test-key", "gemini-2.5-flash-lite", null, "Say hello", 15000))
                .thenReturn("  Hello from Gemini!  ");

        GeminiService service = new GeminiService(properties, invoker);
        GeminiDtos.GenerateResponse response = service.generateStandaloneText(" Say hello ");

        assertEquals("gemini-2.5-flash-lite", response.model());
        assertEquals("Hello from Gemini!", response.text());
        verify(invoker).generateText(eq("test-key"), eq("gemini-2.5-flash-lite"), isNull(), eq("Say hello"), eq(15000));
    }

    @Test
    void generatesGroundedResponseWithSystemInstructionAndSources() {
        GeminiProperties properties = configuredProperties();
        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        when(invoker.generateText(
                eq("test-key"),
                eq("gemini-3.5-flash-lite"),
                eq("SYSTEM_RULES"),
                contains("INSTITUTIONAL_SNAPSHOT:"),
                eq(20000)
        )).thenReturn("There is 1 unallocated offering.");

        GeminiService service = new GeminiService(properties, invoker);
        var context = new AdminAssistantContextService.ContextPayload("{\"unallocatedOfferingsCount\":1}", List.of("Academic Structure"));

        GeminiDtos.AssistantAskResponse response = service.generateGroundedResponse(
                "Which offerings lack faculty?",
                "SYSTEM_RULES",
                context
        );

        assertEquals("gemini-3.5-flash-lite", response.model());
        assertEquals("There is 1 unallocated offering.", response.answer());
        assertEquals(List.of("Academic Structure"), response.dataSources());
    }

    @Test
    void mapsModelNotFound404ApiExceptionWithoutExposingProviderPayload() {
        GeminiProperties properties = configuredProperties();
        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        ApiException notFound = new ClientException(404, "NOT_FOUND", "internal-raw-provider-detail");
        when(invoker.generateText(anyString(), anyString(), isNull(), anyString(), anyInt())).thenThrow(notFound);

        GeminiService service = new GeminiService(properties, invoker);
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.generateStandaloneText("Ping")
        );

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertTrue(ex.getReason().contains("GEMINI_MODEL"));
        assertFalse(ex.getReason().contains("internal-raw-provider-detail"));
    }

    @Test
    void mapsRateLimitApiExceptionWithoutExposingProviderPayload() {
        GeminiProperties properties = configuredProperties();
        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        ApiException rateLimit = new ClientException(429, "RESOURCE_EXHAUSTED", "internal-raw-provider-detail");
        when(invoker.generateText(anyString(), anyString(), isNull(), anyString(), anyInt())).thenThrow(rateLimit);

        GeminiService service = new GeminiService(properties, invoker);
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.generateStandaloneText("Ping")
        );

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertFalse(ex.getReason().contains("internal-raw-provider-detail"));
    }

    @Test
    void mapsTimeoutIoExceptionToGatewayTimeout() {
        GeminiProperties properties = configuredProperties();
        GeminiService.ModelInvoker invoker = mock(GeminiService.ModelInvoker.class);
        when(invoker.generateText(anyString(), anyString(), isNull(), anyString(), anyInt()))
                .thenThrow(new GenAiIOException("Network error", new SocketTimeoutException("Read timed out")));

        GeminiService service = new GeminiService(properties, invoker);
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.generateStandaloneText("Ping")
        );

        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getStatusCode());
    }

    @Test
    void enforcesAdminAuthorizationOnAdminAiController() throws NoSuchMethodException {
        PreAuthorize annotation = AdminAiController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(annotation);
        assertEquals("hasRole('ADMIN')", annotation.value());
        assertNotNull(AdminAiController.class.getMethod("ask", GeminiDtos.AssistantAskRequest.class));
    }

    private GeminiProperties configuredProperties() {
        GeminiProperties properties = new GeminiProperties();
        properties.setApiKey("test-key");
        return properties;
    }
}
