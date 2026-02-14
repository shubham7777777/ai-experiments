package com.example.aiexperiments.gitlab;

import com.example.aiexperiments.gitlab.GitLabModels.*;
import com.example.aiexperiments.loganalyzer.CodeContextStore;
import com.example.aiexperiments.loganalyzer.LogAnalyzerModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class CodeFixGeneratorService {

    private final ChatClient chatClient;
    private final CodeContextStore codeContextStore;
    private final ObjectMapper objectMapper;

    private static final String FIX_GENERATOR_SYSTEM = """
        You are an expert code fixer. Given buggy code and an error analysis,
        generate a COMPLETE fixed version of the code.
        
        Rules:
        1. Fix ONLY the specific bug mentioned
        2. Keep all other code exactly the same
        3. Add appropriate null checks, error handling, or fixes
        4. Maintain the same code style
        5. Add brief comments explaining the fix
        
        Respond with ONLY valid JSON in this format:
        {
            "fixedCode": "Complete fixed code here (full file content)",
            "diff": "Brief description of what changed",
            "explanation": "Why this fix works"
        }
        
        IMPORTANT: The fixedCode must contain the complete, valid Java file.
        """;

    public CodeFixGeneratorService(ChatClient.Builder chatClientBuilder,
                                   CodeContextStore codeContextStore) {
        this.chatClient = chatClientBuilder.build();
        this.codeContextStore = codeContextStore;
        this.objectMapper = new ObjectMapper();
    }

    public CodeFix generateFix(AnalysisResult analysis, String filePath) {
        System.out.println("🔧 Generating code fix for: " + filePath);

        // Get original code
        Optional<CodeFile> codeFile = codeContextStore.findByClassName(
                extractClassName(filePath)
        );

        if (codeFile.isEmpty()) {
            System.out.println("⚠️ Could not find source file: " + filePath);
            return generateGenericFix(analysis, filePath);
        }

        String originalCode = codeFile.get().content();

        // Build prompt WITHOUT using template variables
        // This avoids the StringTemplate parsing issues
        String userPrompt = buildUserPrompt(filePath, originalCode, analysis);

        try {
            // Use direct message construction to avoid template issues
            String response = chatClient.prompt()
                    .messages(
                            new SystemMessage(FIX_GENERATOR_SYSTEM),
                            new UserMessage(userPrompt)
                    )
                    .call()
                    .content();

            // Parse response
            return parseCodeFix(response, filePath, originalCode);

        } catch (Exception e) {
            System.err.println("⚠️ Error generating fix: " + e.getMessage());
            return createFallbackFix(analysis, filePath, originalCode);
        }
    }

    private String buildUserPrompt(String filePath, String originalCode, AnalysisResult analysis) {
        // Escape the code to prevent template parsing issues
        String escapedCode = escapeForPrompt(originalCode);

        StringBuilder prompt = new StringBuilder();
        prompt.append("=== ORIGINAL CODE ===\n");
        prompt.append("File: ").append(filePath).append("\n\n");
        prompt.append(escapedCode).append("\n\n");
        prompt.append("=== ERROR ANALYSIS ===\n");
        prompt.append("Error Type: ").append(analysis.errorType()).append("\n");
        prompt.append("Root Cause: ").append(analysis.rootCause()).append("\n");
        prompt.append("Explanation: ").append(analysis.explanation()).append("\n");
        prompt.append("Suggested Fix: ").append(analysis.suggestedFix()).append("\n\n");
        prompt.append("Generate the complete fixed Java code file.\n");
        prompt.append("Respond with ONLY JSON, no other text.");

        return prompt.toString();
    }

    private String escapeForPrompt(String code) {
        // Remove or escape characters that cause template parsing issues
        // The main culprits are $ followed by { or identifiers
        if (code == null) return "";

        // Replace ${...} patterns that might confuse the template
        // We'll use a simple approach - just return the code as-is
        // The issue is in how we construct the prompt, not the code itself
        return code;
    }

    private CodeFix parseCodeFix(String response, String filePath, String originalCode) {
        try {
            String json = cleanJson(response);
            var node = objectMapper.readTree(json);

            String fixedCode = node.has("fixedCode") ? node.get("fixedCode").asText() : originalCode;
            String diff = node.has("diff") ? node.get("diff").asText() : "Code updated";
            String explanation = node.has("explanation") ? node.get("explanation").asText() : "Fix applied";

            return new CodeFix(
                    filePath,
                    originalCode,
                    fixedCode,
                    diff,
                    explanation
            );

        } catch (Exception e) {
            System.err.println("⚠️ Failed to parse fix response: " + e.getMessage());
            System.err.println("Response was: " + response.substring(0, Math.min(200, response.length())));
            return createFallbackFix(null, filePath, originalCode);
        }
    }

    private CodeFix generateGenericFix(AnalysisResult analysis, String filePath) {
        String genericFix = "// TODO: Apply fix for: " + analysis.errorType() + "\n" +
                "// Root cause: " + analysis.rootCause() + "\n" +
                "// Suggested fix: " + analysis.suggestedFix() + "\n" +
                "// Please manually apply the changes.";

        return new CodeFix(
                filePath,
                "// Original code not found",
                genericFix,
                "Generic fix template - manual review required",
                "Could not find original source file"
        );
    }

    private CodeFix createFallbackFix(AnalysisResult analysis, String filePath, String originalCode) {
        String suggestion = analysis != null
                ? "// Apply fix: " + analysis.suggestedFix()
                : "// Manual fix required";

        return new CodeFix(
                filePath,
                originalCode,
                originalCode + "\n\n" + suggestion,
                "Fallback fix - manual review required",
                "Automatic fix generation failed, please review manually"
        );
    }

    private String extractClassName(String filePath) {
        String fileName = filePath;
        if (fileName.contains("/")) {
            fileName = fileName.substring(fileName.lastIndexOf("/") + 1);
        }
        return fileName.replace(".java", "");
    }

    private String cleanJson(String response) {
        String json = response.trim();

        // Remove markdown code blocks
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }

        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }

        // Find the JSON object
        int startBrace = json.indexOf('{');
        int endBrace = json.lastIndexOf('}');

        if (startBrace != -1 && endBrace != -1 && endBrace > startBrace) {
            json = json.substring(startBrace, endBrace + 1);
        }

        return json.trim();
    }
}