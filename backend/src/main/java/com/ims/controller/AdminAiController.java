package com.ims.controller;

import com.ims.ai.AdminAssistantContextService;
import com.ims.ai.GeminiDtos;
import com.ims.ai.GeminiService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/ai")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAiController {
    private final GeminiService geminiService;
    private final AdminAssistantContextService contextService;

    public AdminAiController(GeminiService geminiService, AdminAssistantContextService contextService) {
        this.geminiService = geminiService;
        this.contextService = contextService;
    }

    @GetMapping("/status")
    public GeminiDtos.StatusResponse status() {
        return geminiService.status();
    }

    @PostMapping("/test")
    public GeminiDtos.GenerateResponse test(@Valid @RequestBody GeminiDtos.PromptRequest request) {
        return geminiService.generateStandaloneText(request.prompt());
    }

    @PostMapping("/ask")
    public GeminiDtos.AssistantAskResponse ask(@Valid @RequestBody GeminiDtos.AssistantAskRequest request) {
        AdminAssistantContextService.ContextPayload context = contextService.buildContextPayload();
        return geminiService.generateGroundedResponse(
                request.question(),
                contextService.getSystemInstruction(),
                context
        );
    }
}
