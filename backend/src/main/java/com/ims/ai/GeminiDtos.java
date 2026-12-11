package com.ims.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class GeminiDtos {

    private GeminiDtos() {
    }

    public record StatusResponse(boolean configured, String model) {
    }

    public record PromptRequest(
            @NotBlank(message = "Prompt is required")
            @Size(max = 1000, message = "Prompt must not exceed 1000 characters")
            String prompt
    ) {
    }

    public record GenerateResponse(String model, String text) {
    }

    public record AssistantAskRequest(
            @NotBlank(message = "Question is required")
            @Size(max = 1000, message = "Question must not exceed 1000 characters")
            String question
    ) {
    }

    public record AssistantAskResponse(String model, String answer, List<String> dataSources) {
    }
}
