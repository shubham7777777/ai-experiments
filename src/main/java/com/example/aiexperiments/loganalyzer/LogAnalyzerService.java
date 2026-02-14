package com.example.aiexperiments.loganalyzer;

import com.example.aiexperiments.loganalyzer.LogAnalyzerModels.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class LogAnalyzerService {

    private final ChatClient chatClient;
    private final CodeContextStore codeContextStore;

    public LogAnalyzerService(ChatClient.Builder chatClientBuilder,
                              CodeContextStore codeContextStore) {
        this.chatClient = chatClientBuilder.build();
        this.codeContextStore = codeContextStore;
    }

    public AnalysisResult analyze(AnalyzeRequest request) {
        System.out.println("\n🔍 Analyzing error...");
        System.out.println("📋 Application: " + request.applicationName());
        System.out.println("🌍 Environment: " + request.environment());

        // Find relevant code files from stack trace
        List<CodeFile> relevantCode = codeContextStore.findByStackTrace(request.stackTrace());
        System.out.println("📁 Found " + relevantCode.size() + " relevant code files");

        // Extract info from stack trace
        StackTraceInfo stackInfo = parseStackTrace(request.stackTrace());

        // Build simple prompt - ask for plain text response, NOT JSON
        String prompt = buildSimplePrompt(request, relevantCode, stackInfo);

        try {
            String response = chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();
            // Parse the plain text response
            return parseTextResponse(response, stackInfo, relevantCode);

        } catch (Exception e) {
            System.err.println("⚠️ AI call failed: " + e.getMessage());
            return createFallbackAnalysis(stackInfo, relevantCode);
        }
    }

    private String buildSimplePrompt(AnalyzeRequest request, List<CodeFile> relevantCode, StackTraceInfo stackInfo) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("Analyze this Java error and provide a brief analysis.\n\n");
        prompt.append("ERROR:\n");
        prompt.append(request.stackTrace()).append("\n\n");

        if (!relevantCode.isEmpty()) {
            prompt.append("RELEVANT CODE:\n");
            for (CodeFile file : relevantCode) {
                prompt.append("File: ").append(file.fileName()).append("\n");
                // Only include first 500 chars to avoid issues
                String content = file.content();
                if (content.length() > 500) {
                    content = content.substring(0, 500) + "...";
                }
                prompt.append(content).append("\n\n");
            }
        }

        prompt.append("Provide your analysis in this EXACT format (plain text, not JSON):\n");
        prompt.append("SEVERITY: [CRITICAL/HIGH/MEDIUM/LOW]\n");
        prompt.append("ERROR_TYPE: [type of error]\n");
        prompt.append("ROOT_CAUSE: [one line description]\n");
        prompt.append("EXPLANATION: [2-3 sentences]\n");
        prompt.append("FIX: [specific fix instructions]\n");
        prompt.append("PREVENTION: [how to prevent this]\n");

        return prompt.toString();
    }

    private AnalysisResult parseTextResponse(String response, StackTraceInfo stackInfo, List<CodeFile> relevantCode) {
        // Parse the plain text response
        Severity severity = extractValue(response, "SEVERITY:", Severity.MEDIUM);
        String errorType = extractStringValue(response, "ERROR_TYPE:", stackInfo.exceptionType);
        String rootCause = extractStringValue(response, "ROOT_CAUSE:", "Null pointer or missing validation");
        String explanation = extractStringValue(response, "EXPLANATION:", response);
        String fix = extractStringValue(response, "FIX:", "Add null checks and validation");
        String prevention = extractStringValue(response, "PREVENTION:", "Add proper error handling");

        List<String> relatedFiles = relevantCode.stream()
                .map(CodeFile::filePath)
                .collect(Collectors.toList());

        // Add file from stack trace if not already present
        if (stackInfo.filePath != null && !relatedFiles.contains(stackInfo.filePath)) {
            relatedFiles.add(0, stackInfo.filePath);
        }

        return new AnalysisResult(
                UUID.randomUUID().toString().substring(0, 8),
                severity,
                errorType,
                rootCause,
                explanation,
                fix,
                generateCodeExample(stackInfo, rootCause),
                relatedFiles,
                List.of(prevention, "Add unit tests", "Use Optional instead of null"),
                Confidence.HIGH,
                LocalDateTime.now()
        );
    }

    private Severity extractValue(String text, String key, Severity defaultValue) {
        String value = extractStringValue(text, key, "").toUpperCase().trim();
        try {
            return Severity.valueOf(value);
        } catch (Exception e) {
            if (text.toLowerCase().contains("critical")) return Severity.CRITICAL;
            if (text.toLowerCase().contains("high")) return Severity.HIGH;
            if (text.toLowerCase().contains("low")) return Severity.LOW;
            return defaultValue;
        }
    }

    private String extractStringValue(String text, String key, String defaultValue) {
        int keyIndex = text.indexOf(key);
        if (keyIndex == -1) return defaultValue;

        int startIndex = keyIndex + key.length();
        int endIndex = text.indexOf("\n", startIndex);
        if (endIndex == -1) endIndex = Math.min(startIndex + 200, text.length());

        String value = text.substring(startIndex, endIndex).trim();
        return value.isEmpty() ? defaultValue : value;
    }

    private String generateCodeExample(StackTraceInfo stackInfo, String rootCause) {
        if (stackInfo.exceptionType.contains("NullPointer")) {
            return "// Add null check:\nif (object != null) {\n    object.method();\n} else {\n    // Handle null case\n    throw new IllegalArgumentException(\"Object cannot be null\");\n}";
        }
        return "// Add appropriate error handling";
    }

    private AnalysisResult createFallbackAnalysis(StackTraceInfo stackInfo, List<CodeFile> relevantCode) {
        return new AnalysisResult(
                UUID.randomUUID().toString().substring(0, 8),
                stackInfo.exceptionType.contains("NullPointer") ? Severity.HIGH : Severity.MEDIUM,
                stackInfo.exceptionType,
                "Error in " + stackInfo.className + "." + stackInfo.methodName,
                "An error occurred at " + stackInfo.className + " line " + stackInfo.lineNumber,
                "Add null checks and proper error handling",
                generateCodeExample(stackInfo, ""),
                relevantCode.stream().map(CodeFile::filePath).collect(Collectors.toList()),
                List.of("Add validation", "Add null checks", "Add unit tests"),
                Confidence.HIGH,
                LocalDateTime.now()
        );
    }

    private StackTraceInfo parseStackTrace(String stackTrace) {
        StackTraceInfo info = new StackTraceInfo();

        // Extract exception type
        Pattern exceptionPattern = Pattern.compile("([a-zA-Z.]+Exception|[a-zA-Z.]+Error)");
        Matcher exceptionMatcher = exceptionPattern.matcher(stackTrace);
        if (exceptionMatcher.find()) {
            info.exceptionType = exceptionMatcher.group(1);
        }

        // Extract first "at" line details
        Pattern atPattern = Pattern.compile("at\\s+([a-zA-Z0-9.]+)\\.([a-zA-Z0-9]+)\\(([^:]+):(\\d+)\\)");
        Matcher atMatcher = atPattern.matcher(stackTrace);
        if (atMatcher.find()) {
            info.fullClassName = atMatcher.group(1);
            info.methodName = atMatcher.group(2);
            info.fileName = atMatcher.group(3);
            info.lineNumber = Integer.parseInt(atMatcher.group(4));

            // Extract simple class name
            int lastDot = info.fullClassName.lastIndexOf('.');
            info.className = lastDot > 0 ? info.fullClassName.substring(lastDot + 1) : info.fullClassName;

            // Build file path
            info.filePath = "src/main/java/" + info.fullClassName.replace(".", "/") + ".java";
        }

        return info;
    }

    private static class StackTraceInfo {
        String exceptionType = "Exception";
        String fullClassName = "Unknown";
        String className = "Unknown";
        String methodName = "unknown";
        String fileName = "Unknown.java";
        String filePath = "src/main/java/Unknown.java";
        int lineNumber = 0;
    }
}