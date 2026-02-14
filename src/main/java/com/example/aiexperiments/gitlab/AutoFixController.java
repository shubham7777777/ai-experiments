package com.example.aiexperiments.gitlab;

import com.example.aiexperiments.gitlab.GitLabModels.*;
import com.example.aiexperiments.loganalyzer.CodeContextStore;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/autofix")
public class AutoFixController {

    private final AutoFixService autoFixService;
    private final GitLabService gitLabService;
    private final CodeContextStore codeContextStore;

    public AutoFixController(AutoFixService autoFixService,
                             GitLabService gitLabService,
                             CodeContextStore codeContextStore) {
        this.autoFixService = autoFixService;
        this.gitLabService = gitLabService;
        this.codeContextStore = codeContextStore;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "ready",
                "gitlabConfigured", gitLabService.isConfigured(),
                "gitlabConfig", gitLabService.getConfig()
        );
    }

    @PostMapping("/analyze-and-fix")
    public AutoFixResult analyzeAndFix(@RequestBody AutoFixRequest request) {
        return autoFixService.analyzeAndFix(request);
    }

    @PostMapping("/index-gitlab")
    public Map<String, Object> indexGitLabRepo() {
        int count = gitLabService.indexRepository(codeContextStore);
        return Map.of(
                "status", "success",
                "filesIndexed", count,
                "message", "Repository indexed successfully"
        );
    }

    @GetMapping("/indexed-files")
    public Map<String, Object> listIndexedFiles() {
        var files = codeContextStore.getAllFiles();
        return Map.of(
                "count", files.size(),
                "files", files.stream()
                        .map(f -> Map.of("name", f.fileName(), "path", f.filePath()))
                        .toList()
        );
    }

    @GetMapping("/test/npe")
    public AutoFixResult testNPE(@RequestParam(defaultValue = "false") boolean createMR) {
        return autoFixService.analyzeAndFix(new AutoFixRequest(
                SAMPLE_NPE,
                "buggy-demo-app",
                "development",
                createMR
        ));
    }

    private static final String SAMPLE_NPE = """
        java.lang.NullPointerException: Cannot invoke method getEmail() on null object
            at com.example.buggy.service.UserService.getUserEmail(UserService.java:22)
            at com.example.buggy.controller.ErrorTriggerController.triggerUserNPE(ErrorTriggerController.java:34)
            at org.springframework.web.servlet.FrameworkServlet.service(FrameworkServlet.java:897)
        """;
}