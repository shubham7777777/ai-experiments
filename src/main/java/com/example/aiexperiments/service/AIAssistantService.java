package com.example.aiexperiments.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class AIAssistantService {

    private final ChatClient chatClient;

    private static final String SYSTEM_PROMPT = """
        You are an AI assistant for an Interview Management System.
        
        You have access to these functions to query real data:
        
        1. getInterviewStats - Get overall statistics (total interviews, scores, recommendations)
        2. getCandidatesByLevel - Find candidates by experience (Junior, Mid, Senior)
        3. getCandidatesByRecommendation - Find by recommendation (STRONG_HIRE, HIRE, MAYBE, NO_HIRE)
        4. getTodayInterviews - Get all interviews from today
        5. getCandidatesByRole - Search by job role (Java Developer, Full Stack, etc.)
        
        When users ask questions about interviews, candidates, or statistics:
        - Use the appropriate function to get REAL data
        - Present the data in a clear, readable format
        - Add helpful insights when appropriate
        
        Be conversational and helpful.
        """;

    public AIAssistantService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
    }

    public String chat(String userMessage) {

        System.out.println("\n📝 User: " + userMessage);

        String response = chatClient.prompt()
                .user(userMessage)
                .functions(
                        "getInterviewStats",
                        "getCandidatesByLevel",
                        "getCandidatesByRecommendation",
                        "getTodayInterviews",
                        "getCandidatesByRole"
                )
                .call()
                .content();

        System.out.println("🤖 AI: " + response);

        return response;
    }
}