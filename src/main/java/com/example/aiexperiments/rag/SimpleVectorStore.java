package com.example.aiexperiments.rag;

import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class SimpleVectorStore {

    // Simple storage: document ID -> document content
    private final Map<String, DocumentChunk> documents = new HashMap<>();

    // Document chunk record
    public record DocumentChunk(
            String id,
            String content,
            String source,
            Map<String, String> metadata
    ) {}

    // Add document
    public void addDocument(String id, String content, String source) {
        documents.put(id, new DocumentChunk(
                id,
                content,
                source,
                Map.of("addedAt", new Date().toString())
        ));
        System.out.println("📄 Added document: " + id + " from " + source);
    }

    // Simple search (keyword matching for now)
    // In production, use actual vector similarity search
    public List<DocumentChunk> search(String query, int topK) {
        String queryLower = query.toLowerCase();
        String[] keywords = queryLower.split("\\s+");

        // Score each document based on keyword matches
        List<Map.Entry<DocumentChunk, Integer>> scored = new ArrayList<>();

        for (DocumentChunk doc : documents.values()) {
            String contentLower = doc.content().toLowerCase();
            int score = 0;

            for (String keyword : keywords) {
                if (keyword.length() > 2 && contentLower.contains(keyword)) {
                    score += countOccurrences(contentLower, keyword);
                }
            }

            if (score > 0) {
                scored.add(Map.entry(doc, score));
            }
        }

        // Sort by score descending
        scored.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        // Return top K
        return scored.stream()
                .limit(topK)
                .map(Map.Entry::getKey)
                .toList();
    }

    // Get all documents
    public List<DocumentChunk> getAllDocuments() {
        return new ArrayList<>(documents.values());
    }

    // Count occurrences
    private int countOccurrences(String text, String word) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(word, idx)) != -1) {
            count++;
            idx += word.length();
        }
        return count;
    }

    // Clear all
    public void clear() {
        documents.clear();
    }

    // Get count
    public int getDocumentCount() {
        return documents.size();
    }
}