package com.example.aiexperiments.gitlab;

import java.time.LocalDateTime;
import java.util.List;

public class GitLabModels {

    // ===== REQUEST MODELS =====

    public record CreateMRRequest(
            String analysisId,           // Link to log analysis
            String filePath,             // File to fix
            String originalCode,         // Current code
            String fixedCode,            // AI-generated fix
            String commitMessage,        // Commit message
            String mrTitle,              // MR title
            String mrDescription         // MR description
    ) {}

    public record AutoFixRequest(
            String stackTrace,
            String applicationName,
            String environment,
            boolean autoCreateMR         // If true, auto-create MR
    ) {}

    // ===== RESPONSE MODELS =====

    public record MRResult(
            String mrId,
            String mrUrl,
            String branchName,
            String status,
            String title,
            LocalDateTime createdAt
    ) {}

    public record AutoFixResult(
            String analysisId,
            String severity,
            String rootCause,
            String suggestedFix,
            CodeFix codeFix,
            MRResult mergeRequest,       // null if autoCreateMR=false
            String message
    ) {}

    public record CodeFix(
            String filePath,
            String originalCode,
            String fixedCode,
            String diff,
            String explanation
    ) {}

    // ===== GITLAB CONFIG =====

    public record GitLabConfig(
            String url,
            String token,
            Long projectId,
            String defaultBranch
    ) {}
}