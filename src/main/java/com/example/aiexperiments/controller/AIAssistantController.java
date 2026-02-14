package com.example.aiexperiments.controller;

import com.example.aiexperiments.service.AIAssistantService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/assistant")
public class AIAssistantController {

    private final AIAssistantService assistantService;

    public AIAssistantController(AIAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @GetMapping("/health")
    public String health() {
        return "AI Assistant with Function Calling is ready!";
    }

    // Chat with function calling
    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        String response = assistantService.chat(request.message());
        return new ChatResponse(response);
    }

    // Simple GET for browser testing
    @GetMapping("/chat")
    public ChatResponse chatGet(@RequestParam String message) {
        String response = assistantService.chat(message);
        return new ChatResponse(response);
    }
}
