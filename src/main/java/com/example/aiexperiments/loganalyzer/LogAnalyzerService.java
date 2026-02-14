package com.example.aiexperiments.loganalyzer;

import com.example.aiexperiments.loganalyzer.LogAnalyzerModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LogAnalyzerService {

    private final ChatClient chatClient;
    private final CodeContextStore codeContextStore;
    private final ObjectMapper objectMapper;

    private static final String ANALYZER_SYSTEM_PROMPT = """
        You are an expert Java/Spring Boot debugger with 15 years of experience.
        
        Your role:
        1. Analyze stack traces and error logs
        2. Identify the ROOT CAUSE (not just the symptom)
        3. Explain WHY the error occurred in simple terms
        4. Provide SPECIFIC, actionable fixes with code examples
        5. Suggest prevention strategies
        
        When analyzing:
        - Look at the full stack trace
        - Consider the code context provided
        - Think about common patterns that cause this error
        - Consider the environment (production, staging, dev)
        
        Be specific and practical. Developers should be able to fix the issue immediately.
        """;

    public LogAnalyzerService(ChatClient.Builder chatClientBuilder,
                              CodeContextStore codeContextStore) {
        this.chatClient = chatClientBuilder.build();
        this.codeContextStore = codeContextStore;
        this.objectMapper = new ObjectMapper();
    }

    public AnalysisResult analyze(AnalyzeRequest request) {
        System.out.println("\n🔍 Analyzing error...");
        System.out.println("📋 Application: " + request.applicationName());
        System.out.println("🌍 Environment: " + request.environment());

        // Step 1: Find relevant code files from stack trace
        List<CodeFile> relevantCode = codeContextStore.findByStackTrace(request.stackTrace());
        System.out.println("📁 Found " + relevantCode.size() + " relevant code files");

        // Step 2: Build code context
        String codeContext = relevantCode.stream()
                .map(file -> "=== " + file.filePath() + " ===\n" + file.content())
                .collect(Collectors.joining("\n\n"));

        // Step 3: Build analysis prompt
        String userPrompt = buildAnalysisPrompt(request, codeContext);

        // Step 4: Call LLM
        String response = chatClient.prompt()
                .system(ANALYZER_SYSTEM_PROMPT)
                .user(userPrompt)
                .call()
                .content();

        // Step 5: Parse response
        AnalysisResult result = parseAnalysisResult(response, relevantCode);

        System.out.println("✅ Analysis complete: " + result.severity() + " severity");

        return result;
    }

    private String buildAnalysisPrompt(AnalyzeRequest request, String codeContext) {
        return """
            Analyze this error and provide a detailed diagnosis.
            
            === ERROR/STACK TRACE ===
            %s
            
            === APPLICATION INFO ===
            Application: %s
            Environment: %s
            Additional Context: %s
            
            === RELEVANT CODE FROM CODEBASE ===
            %s
            
            === REQUIRED RESPONSE FORMAT (JSON) ===
            {
                "severity": "CRITICAL|HIGH|MEDIUM|LOW",
                "errorType": "Type of error (e.g., NullPointerException, ConnectionTimeout)",
                "rootCause": "One sentence describing the root cause",
                "explanation": "Detailed explanation of why this happened (2-3 sentences)",
                "suggestedFix": "Step-by-step fix instructions",
                "codeExample": "Code snippet showing the fix",
                "preventionTips": ["tip1", "tip2", "tip3"],
                "confidence": "HIGH|MEDIUM|LOW"
            }
            
            Analyze thoroughly and respond with ONLY the JSON.
            """.formatted(
                request.stackTrace(),
                request.applicationName() != null ? request.applicationName() : "Unknown",
                request.environment() != null ? request.environment() : "Unknown",
                request.additionalContext() != null ? request.additionalContext() : "None provided",
                codeContext.isEmpty() ? "No matching code found in codebase" : codeContext
        );
    }

    private AnalysisResult parseAnalysisResult(String response, List<CodeFile> relevantCode) {
        try {
            String json = cleanJson(response);
            var node = objectMapper.readTree(json);

            List<String> preventionTips = new ArrayList<>();
            if (node.has("preventionTips")) {
                for (var tip : node.get("preventionTips")) {
                    preventionTips.add(tip.asText());
                }
            }

            List<String> relatedFiles = relevantCode.stream()
                    .map(CodeFile::filePath)
                    .toList();

            return new AnalysisResult(
                    UUID.randomUUID().toString().substring(0, 8),
                    Severity.valueOf(node.get("severity").asText()),
                    node.get("errorType").asText(),
                    node.get("rootCause").asText(),
                    node.get("explanation").asText(),
                    node.get("suggestedFix").asText(),
                    node.has("codeExample") ? node.get("codeExample").asText() : "",
                    relatedFiles,
                    preventionTips,
                    Confidence.valueOf(node.get("confidence").asText()),
                    LocalDateTime.now()
            );

        } catch (Exception e) {
            System.err.println("⚠️ Failed to parse AI response: " + e.getMessage());

            // Return basic result if parsing fails
            return new AnalysisResult(
                    UUID.randomUUID().toString().substring(0, 8),
                    Severity.MEDIUM,
                    "Unknown",
                    "Could not determine root cause automatically",
                    response,  // Include raw response as explanation
                    "Please review manually",
                    "",
                    relevantCode.stream().map(CodeFile::filePath).toList(),
                    List.of("Review stack trace manually", "Check logs for more context"),
                    Confidence.LOW,
                    LocalDateTime.now()
            );
        }
    }

    private String cleanJson(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) json = json.substring(7);
        else if (json.startsWith("```")) json = json.substring(3);
        if (json.endsWith("```")) json = json.substring(0, json.length() - 3);
        return json.trim();
    }
}