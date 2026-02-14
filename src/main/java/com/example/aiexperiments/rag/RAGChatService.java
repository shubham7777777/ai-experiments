package com.example.aiexperiments.rag;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RAGChatService {

    private final ChatClient chatClient;
    private final SimpleVectorStore vectorStore;

    private static final String SYSTEM_PROMPT = """
        You are a helpful technical assistant that answers questions based on provided documentation.
        
        Rules:
        1. ONLY answer based on the provided context
        2. If the context doesn't contain the answer, say "I don't have information about that in my documentation"
        3. Quote relevant parts of the documentation when helpful
        4. Be specific and provide code examples when available
        5. If asked about something outside the documentation, suggest what topics you CAN help with
        """;

    public RAGChatService(ChatClient.Builder chatClientBuilder, SimpleVectorStore vectorStore) {
        this.chatClient = chatClientBuilder.build();
        this.vectorStore = vectorStore;
    }

    public RAGResponse chat(String question) {
        System.out.println("\n🔍 Question: " + question);

        // Step 1: Search for relevant documents
        List<SimpleVectorStore.DocumentChunk> relevantDocs = vectorStore.search(question, 3);

        System.out.println("📚 Found " + relevantDocs.size() + " relevant documents");

        if (relevantDocs.isEmpty()) {
            return new RAGResponse(
                    "I couldn't find any relevant documentation for your question. " +
                            "Try asking about: Spring exceptions, Kafka, database config, security, or microservices.",
                    List.of(),
                    question
            );
        }

        // Step 2: Build context from documents
        String context = relevantDocs.stream()
                .map(doc -> "--- Document: " + doc.id() + " ---\n" + doc.content())
                .collect(Collectors.joining("\n\n"));

        // Step 3: Build prompt with context
        String userPrompt = """
            Based on the following documentation, answer the question.
            
            DOCUMENTATION:
            %s
            
            QUESTION: %s
            
            Provide a clear, helpful answer based on the documentation above.
            """.formatted(context, question);

        // Step 4: Call LLM
        String response = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(userPrompt)
                .call()
                .content();

        System.out.println("✅ Generated response");

        // Return response with sources
        List<String> sources = relevantDocs.stream()
                .map(SimpleVectorStore.DocumentChunk::id)
                .toList();

        return new RAGResponse(response, sources, question);
    }

    // Response record
    public record RAGResponse(
            String answer,
            List<String> sources,
            String originalQuestion
    ) {}
}