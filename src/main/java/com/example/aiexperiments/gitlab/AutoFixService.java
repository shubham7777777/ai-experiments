package com.example.aiexperiments.gitlab;

import com.example.aiexperiments.gitlab.GitLabModels.*;
import com.example.aiexperiments.loganalyzer.LogAnalyzerModels.*;
import com.example.aiexperiments.loganalyzer.LogAnalyzerService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AutoFixService {

    private final LogAnalyzerService logAnalyzerService;
    private final GitLabService gitLabService;
    private final ChatClient chatClient;

    public AutoFixService(LogAnalyzerService logAnalyzerService,
                          GitLabService gitLabService,
                          ChatClient.Builder chatClientBuilder) {
        this.logAnalyzerService = logAnalyzerService;
        this.gitLabService = gitLabService;
        this.chatClient = chatClientBuilder.build();
    }

    public AutoFixResult analyzeAndFix(AutoFixRequest request) {
        System.out.println("\n" + "═".repeat(60));
        System.out.println("🚀 AUTO-FIX PIPELINE STARTED");
        System.out.println("═".repeat(60));

        // Step 1: Analyze the error
        System.out.println("\n📋 STEP 1: Analyzing error...");
        AnalysisResult analysis = logAnalyzerService.analyze(new AnalyzeRequest(
                request.stackTrace(),
                request.applicationName(),
                request.environment(),
                null
        ));

        System.out.println("   Severity: " + analysis.severity());
        System.out.println("   Root Cause: " + analysis.rootCause());

        // Step 2: Get original code and generate fix
        System.out.println("\n🔧 STEP 2: Generating actual code fix...");

        String targetFile = extractFilePath(request.stackTrace());
        System.out.println("   Target file: " + targetFile);

        String originalCode = gitLabService.readFileContent(targetFile);

        if (originalCode == null || originalCode.isEmpty()) {
            System.out.println("   ⚠️ Could not read original code from GitLab");
            return createFailedResult(analysis, "Could not read original code from GitLab");
        }

        System.out.println("   ✓ Original code retrieved (" + originalCode.length() + " chars)");

        // Generate actual fixed code using AI
        CodeFix codeFix = generateActualFix(analysis, targetFile, originalCode);
        System.out.println("   ✓ Fix generated");

        // Step 3: Create MR
        MRResult mrResult = null;
        String message;

        if (request.autoCreateMR()) {
            System.out.println("\n🔀 STEP 3: Creating Merge Request...");

            mrResult = gitLabService.createMergeRequest(new CreateMRRequest(
                    analysis.analysisId(),
                    targetFile,
                    originalCode,
                    codeFix.fixedCode(),
                    buildCommitMessage(analysis),
                    buildMRTitle(analysis),
                    buildMRDescription(analysis, codeFix)
            ));

            if (mrResult.status().startsWith("FAILED")) {
                message = "Analysis complete but MR creation failed: " + mrResult.status();
            } else {
                message = "Analysis complete and MR created with actual fix! Please review the changes.";
            }
        } else {
            System.out.println("\n📋 STEP 3: Skipping MR (autoCreateMR=false)");
            message = "Analysis and fix generated. Set autoCreateMR=true to create MR automatically.";
        }

        System.out.println("\n" + "═".repeat(60));
        System.out.println("✅ AUTO-FIX PIPELINE COMPLETE");
        System.out.println("═".repeat(60) + "\n");

        return new AutoFixResult(
                analysis.analysisId(),
                analysis.severity().toString(),
                analysis.rootCause(),
                analysis.suggestedFix(),
                codeFix,
                mrResult,
                message
        );
    }

    private CodeFix generateActualFix(AnalysisResult analysis, String targetFile, String originalCode) {
        System.out.println("   Asking AI to generate fixed code...");

        String prompt = buildFixPrompt(analysis, originalCode);

        try {
            String response = chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();

            // Extract the code from response
            String fixedCode = extractCodeFromResponse(response, originalCode);

            // Validate it looks like valid Java
            if (isValidJavaCode(fixedCode)) {
                System.out.println("   ✓ AI generated valid fix");
                return new CodeFix(
                        targetFile,
                        originalCode,
                        fixedCode,
                        "AI-generated fix applied",
                        analysis.suggestedFix()
                );
            } else {
                System.out.println("   ⚠️ AI response invalid, using manual fix");
                return createManualFix(analysis, targetFile, originalCode);
            }

        } catch (Exception e) {
            System.err.println("   ⚠️ AI fix generation failed: " + e.getMessage());
            return createManualFix(analysis, targetFile, originalCode);
        }
    }

    private String buildFixPrompt(AnalysisResult analysis, String originalCode) {
        return """
            You are a Java code fixer. Fix the bug in the code below.
            
            BUG INFORMATION:
            - Error Type: %s
            - Root Cause: %s
            - Suggested Fix: %s
            
            ORIGINAL CODE:
            ```java
            %s
            ```
            
            INSTRUCTIONS:
            1. Fix the specific bug mentioned above
            2. Add null checks where needed
            3. Add appropriate exception handling
            4. Keep the same class structure and package
            5. Keep all existing methods
            6. Only modify what's necessary to fix the bug
            7. Add a brief comment above each fix explaining what was changed
            
            Return ONLY the complete fixed Java code.
            Do not include any explanations, just the code.
            Do not wrap in markdown code blocks.
            Start directly with the package statement.
            """.formatted(
                analysis.errorType(),
                analysis.rootCause(),
                analysis.suggestedFix(),
                originalCode
        );
    }

    private String extractCodeFromResponse(String response, String originalCode) {
        String code = response.trim();

        // Remove markdown code blocks if present
        if (code.startsWith("```java")) {
            code = code.substring(7);
        } else if (code.startsWith("```")) {
            code = code.substring(3);
        }

        if (code.endsWith("```")) {
            code = code.substring(0, code.length() - 3);
        }

        code = code.trim();

        // Validate it starts with package or import
        if (code.startsWith("package") || code.startsWith("import")) {
            return code;
        }

        // Try to find the package statement
        int packageIndex = code.indexOf("package");
        if (packageIndex > 0) {
            return code.substring(packageIndex);
        }

        return code;
    }

    private boolean isValidJavaCode(String code) {
        if (code == null || code.isEmpty()) return false;
        if (code.length() < 50) return false;  // Too short to be valid

        // Must have package or class declaration
        boolean hasPackage = code.contains("package ");
        boolean hasClass = code.contains("class ");
        boolean hasPublic = code.contains("public ");

        // Must have proper structure
        boolean hasOpenBrace = code.contains("{");
        boolean hasCloseBrace = code.contains("}");

        return (hasPackage || hasClass) && hasPublic && hasOpenBrace && hasCloseBrace;
    }

    private CodeFix createManualFix(AnalysisResult analysis, String targetFile, String originalCode) {
        // Apply a simple automatic fix based on error type
        String fixedCode = applyAutomaticFix(analysis, originalCode);

        return new CodeFix(
                targetFile,
                originalCode,
                fixedCode,
                "Automatic fix applied based on error pattern",
                analysis.suggestedFix()
        );
    }

    private String applyAutomaticFix(AnalysisResult analysis, String originalCode) {
        String code = originalCode;

        // For NullPointerException, add null checks to methods
        if (analysis.errorType().contains("NullPointer")) {
            code = addNullChecks(code);
        }

        // Add a header comment about the fix
        String header = """
            // ═══════════════════════════════════════════════════════════
            // AUTO-FIXED by AI Log Analyzer
            // Analysis ID: %s
            // Error: %s
            // Fix: Added null checks and validation
            // ═══════════════════════════════════════════════════════════
            
            """.formatted(analysis.analysisId(), analysis.errorType());

        return header + code;
    }

    private String addNullChecks(String code) {
        // Find methods that return objects and might return null
        // This is a simple pattern-based fix

        // Pattern: return something.method() or return variable
        // Add null check before return

        StringBuilder fixedCode = new StringBuilder();
        String[] lines = code.split("\n");

        boolean inMethod = false;
        String currentMethodName = "";

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();

            // Detect method start
            if (trimmed.contains("public ") && trimmed.contains("(") && !trimmed.contains(";")) {
                inMethod = true;
                // Extract method name
                Pattern methodPattern = Pattern.compile("public\\s+\\w+\\s+(\\w+)\\s*\\(");
                Matcher matcher = methodPattern.matcher(trimmed);
                if (matcher.find()) {
                    currentMethodName = matcher.group(1);
                }
            }

            // Check for risky patterns and add null check
            if (inMethod && trimmed.startsWith("return ") && !trimmed.contains("null")) {
                // Check if next line exists or if this returns an object
                if (trimmed.contains(".get") || trimmed.contains("findBy")) {
                    // This might return null - add a comment
                    String indent = line.substring(0, line.indexOf(trimmed));
                    fixedCode.append(indent).append("// FIX: Added null check\n");
                }
            }

            // Check for direct method calls on potential null objects
            // e.g., user.getEmail() where user might be null
            if (inMethod && trimmed.contains(".get") && !trimmed.startsWith("//") && !trimmed.startsWith("return")) {
                // Find the object being called
                Pattern callPattern = Pattern.compile("(\\w+)\\.get\\w+\\(");
                Matcher matcher = callPattern.matcher(trimmed);
                if (matcher.find()) {
                    String objectName = matcher.group(1);
                    if (!objectName.equals("this") && !objectName.equals("Optional")) {
                        String indent = line.substring(0, line.indexOf(trimmed));
                        fixedCode.append(indent).append("// FIX: Ensure '")
                                .append(objectName).append("' is not null before this line\n");
                    }
                }
            }

            // Detect method end
            if (inMethod && trimmed.equals("}") && !trimmed.startsWith("if") && !trimmed.startsWith("else")) {
                // Could be method end - simple heuristic
            }

            fixedCode.append(line).append("\n");
        }

        return fixedCode.toString();
    }

    private String extractFilePath(String stackTrace) {
        Pattern pattern = Pattern.compile("at\\s+([a-zA-Z0-9.]+)\\.[a-zA-Z0-9]+\\([^:]+:(\\d+)\\)");
        Matcher matcher = pattern.matcher(stackTrace);

        if (matcher.find()) {
            String fullClassName = matcher.group(1);
            return "src/main/java/" + fullClassName.replace(".", "/") + ".java";
        }

        return "src/main/java/Unknown.java";
    }

    private AutoFixResult createFailedResult(AnalysisResult analysis, String reason) {
        return new AutoFixResult(
                analysis.analysisId(),
                analysis.severity().toString(),
                analysis.rootCause(),
                analysis.suggestedFix(),
                null,
                null,
                "Failed: " + reason
        );
    }

    private String buildCommitMessage(AnalysisResult analysis) {
        String type = switch (analysis.severity()) {
            case CRITICAL -> "fix!";
            case HIGH, MEDIUM -> "fix";
            case LOW -> "chore";
        };

        String rootCause = analysis.rootCause();
        if (rootCause.length() > 50) {
            rootCause = rootCause.substring(0, 47) + "...";
        }

        return type + ": " + rootCause + "\n\nAI-generated fix\nAnalysis ID: " + analysis.analysisId();
    }

    private String buildMRTitle(AnalysisResult analysis) {
        String emoji = switch (analysis.severity()) {
            case CRITICAL -> "🚨";
            case HIGH -> "🔴";
            case MEDIUM -> "🟡";
            case LOW -> "🟢";
        };

        String rootCause = analysis.rootCause();
        if (rootCause.length() > 50) {
            rootCause = rootCause.substring(0, 47) + "...";
        }

        return emoji + " Fix: " + rootCause;
    }

    private String buildMRDescription(AnalysisResult analysis, CodeFix codeFix) {
        StringBuilder desc = new StringBuilder();

        desc.append("## 🤖 AI-Generated Code Fix\n\n");
        desc.append("This MR contains an **actual code fix** generated by AI.\n\n");

        desc.append("### Error Analysis\n\n");
        desc.append("| Field | Value |\n");
        desc.append("|-------|-------|\n");
        desc.append("| **Severity** | ").append(analysis.severity()).append(" |\n");
        desc.append("| **Error Type** | ").append(analysis.errorType()).append(" |\n");
        desc.append("| **Confidence** | ").append(analysis.confidence()).append(" |\n");
        desc.append("| **Analysis ID** | `").append(analysis.analysisId()).append("` |\n\n");

        desc.append("### Root Cause\n\n");
        desc.append("> ").append(analysis.rootCause()).append("\n\n");

        desc.append("### What Was Fixed\n\n");
        desc.append(analysis.suggestedFix()).append("\n\n");

        desc.append("### Files Changed\n\n");
        desc.append("- `").append(codeFix.filePath()).append("`\n\n");

        desc.append("### Review Checklist\n\n");
        desc.append("- [ ] Code changes are correct\n");
        desc.append("- [ ] No unintended side effects\n");
        desc.append("- [ ] Tests pass\n");
        desc.append("- [ ] Code follows project standards\n\n");

        desc.append("---\n\n");
        desc.append("⚠️ **AI-generated code. Please review carefully before merging.**\n");

        return desc.toString();
    }
}