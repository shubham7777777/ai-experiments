package com.example.aiexperiments.controller;

import com.example.aiexperiments.rag.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/docs")
public class RAGController {

    private final RAGChatService ragChatService;
    private final DocumentLoaderService documentLoaderService;
    private final SimpleVectorStore vectorStore;

    public RAGController(
            RAGChatService ragChatService,
            DocumentLoaderService documentLoaderService,
            SimpleVectorStore vectorStore) {
        this.ragChatService = ragChatService;
        this.documentLoaderService = documentLoaderService;
        this.vectorStore = vectorStore;
    }

    @GetMapping("/health")
    public String health() {
        return "RAG System is ready! Documents loaded: " + vectorStore.getDocumentCount();
    }

    // Load sample documentation
    @PostMapping("/load-samples")
    public Map<String, Object> loadSampleDocs() {
        documentLoaderService.loadSampleDocs();
        return Map.of(
                "status", "success",
                "documentsLoaded", vectorStore.getDocumentCount(),
                "message", "Sample documentation loaded successfully"
        );
    }

    // Add custom document
    @PostMapping("/add")
    public Map<String, Object> addDocument(@RequestBody AddDocRequest request) {
        documentLoaderService.addDocument(request.id(), request.content());
        return Map.of(
                "status", "success",
                "documentId", request.id(),
                "totalDocuments", vectorStore.getDocumentCount()
        );
    }

    // List all documents
    @GetMapping("/list")
    public Map<String, Object> listDocuments() {
        List<String> docIds = vectorStore.getAllDocuments().stream()
                .map(SimpleVectorStore.DocumentChunk::id)
                .toList();

        return Map.of(
                "count", docIds.size(),
                "documents", docIds
        );
    }

    // Chat with documents (POST)
    @PostMapping("/chat")
    public RAGChatService.RAGResponse chat(@RequestBody ChatRequest request) {
        return ragChatService.chat(request.question());
    }

    // Chat with documents (GET - for browser testing)
    @GetMapping("/chat")
    public RAGChatService.RAGResponse chatGet(@RequestParam String question) {
        return ragChatService.chat(question);
    }
}

record AddDocRequest(String id, String content) {}
