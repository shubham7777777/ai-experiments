package com.example.aiexperiments.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatClient chatClient;

    public ChatController(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    // Health check
    @GetMapping("/health")
    public String health() {
        return "AI Service is running!";
    }

    // Simple GET - test from browser
    @GetMapping
    public String chat(@RequestParam String message) {

        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    // POST with JSON body
    @PostMapping
    public ChatResponse chatPost(@RequestBody ChatRequest request) {

        String response = chatClient.prompt()
                .user(request.message())
                .call()
                .content();

        return new ChatResponse(response);
    }
}

record ChatRequest(String question, String message) {}
record ChatResponse(String response) {}