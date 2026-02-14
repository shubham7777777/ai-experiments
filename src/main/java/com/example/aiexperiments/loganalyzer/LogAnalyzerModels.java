package com.example.aiexperiments.loganalyzer;

import java.time.LocalDateTime;
import java.util.List;

public class LogAnalyzerModels {

    // ===== REQUEST MODELS =====

    public record AnalyzeRequest(
            String stackTrace,
            String applicationName,
            String environment,        // "production", "staging", "dev"
            String additionalContext   // Optional: what user was doing
    ) {}

    // ===== RESPONSE MODELS =====

    public record AnalysisResult(
            String analysisId,
            Severity severity,
            String errorType,
            String rootCause,
            String explanation,
            String suggestedFix,
            String codeExample,
            List<String> relatedFiles,
            List<String> preventionTips,
            Confidence confidence,
            LocalDateTime analyzedAt
    ) {}

    public enum Severity {
        CRITICAL,  // System down, data loss risk
        HIGH,      // Major feature broken
        MEDIUM,    // Feature partially working
        LOW        // Minor issue, cosmetic
    }

    public enum Confidence {
        HIGH,      // Very sure about analysis
        MEDIUM,    // Reasonably confident
        LOW        // Best guess, needs verification
    }

    // ===== CODE CONTEXT =====

    public record CodeFile(
            String fileName,
            String filePath,
            String content,
            String language
    ) {}

    public record CodeSearchResult(
            List<CodeFile> relevantFiles,
            int totalFound
    ) {}
}