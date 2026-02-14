package com.example.aiexperiments.gitlab;

import com.example.aiexperiments.gitlab.GitLabModels.*;
import jakarta.annotation.PostConstruct;
import org.gitlab4j.api.GitLabApi;
import org.gitlab4j.api.GitLabApiException;
import org.gitlab4j.api.models.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class GitLabService {

    @Value("${gitlab.url}")
    private String gitlabUrl;

    @Value("${gitlab.token}")
    private String gitlabToken;

    @Value("${gitlab.project-id}")
    private Long projectId;

    @Value("${gitlab.default-branch}")
    private String defaultBranch;

    private GitLabApi gitLabApi;
    private boolean isConfigured = false;

    @PostConstruct
    public void init() {
        try {
            if (gitlabToken != null && !gitlabToken.equals("your-token-here")) {
                this.gitLabApi = new GitLabApi(gitlabUrl, gitlabToken);
                this.isConfigured = true;
                System.out.println("✅ GitLab API configured successfully");
            } else {
                System.out.println("⚠️ GitLab token not configured - MR creation disabled");
                System.out.println("   Set GITLAB_TOKEN environment variable to enable");
            }
        } catch (Exception e) {
            System.out.println("⚠️ GitLab API initialization failed: " + e.getMessage());
        }
    }

    public boolean isConfigured() {
        return isConfigured;
    }

    public MRResult createMergeRequest(CreateMRRequest request) {

        if (!isConfigured) {
            return simulateMRCreation(request);
        }

        try {
            // Step 1: Generate branch name
            String branchName = generateBranchName(request.analysisId());
            System.out.println("🌿 Creating branch: " + branchName);

            // Step 2: Create branch from default branch
            gitLabApi.getRepositoryApi().createBranch(
                    projectId,
                    branchName,
                    defaultBranch
            );

            // Step 3: Commit the fix
            System.out.println("📝 Committing fix to: " + request.filePath());

            CommitAction commitAction = new CommitAction()
                    .withAction(CommitAction.Action.UPDATE)
                    .withFilePath(request.filePath())
                    .withContent(request.fixedCode());

            gitLabApi.getCommitsApi().createCommit(
                    projectId,
                    branchName,
                    request.commitMessage(),
                    null,  // start branch
                    null,  // author email
                    null,  // author name
                    commitAction
            );

            // Step 4: Create Merge Request
            System.out.println("🔀 Creating Merge Request...");

            MergeRequestParams params = new MergeRequestParams()
                    .withSourceBranch(branchName)
                    .withTargetBranch(defaultBranch)
                    .withTitle(request.mrTitle())
                    .withDescription(request.mrDescription())
                    .withRemoveSourceBranch(true)
                    .withSquash(true);

            MergeRequest mr = gitLabApi.getMergeRequestApi()
                    .createMergeRequest(projectId, params);

            System.out.println("✅ MR created: " + mr.getWebUrl());

            return new MRResult(
                    mr.getIid().toString(),
                    mr.getWebUrl(),
                    branchName,
                    "CREATED",
                    mr.getTitle(),
                    LocalDateTime.now()
            );

        } catch (GitLabApiException e) {
            System.err.println("❌ GitLab API error: " + e.getMessage());
            return new MRResult(
                    null,
                    null,
                    null,
                    "FAILED: " + e.getMessage(),
                    request.mrTitle(),
                    LocalDateTime.now()
            );
        }
    }

    // Simulate MR creation when GitLab not configured
    private MRResult simulateMRCreation(CreateMRRequest request) {
        System.out.println("\n🎭 SIMULATING MR CREATION (GitLab not configured)");
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        String branchName = generateBranchName(request.analysisId());

        System.out.println("🌿 Would create branch: " + branchName);
        System.out.println("📝 Would update file: " + request.filePath());
        System.out.println("💬 Commit message: " + request.commitMessage());
        System.out.println("🔀 MR Title: " + request.mrTitle());
        System.out.println("\n📄 Fixed Code Preview:");
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        // Show first 500 chars of fixed code
        String preview = request.fixedCode();
        if (preview.length() > 500) {
            preview = preview.substring(0, 500) + "\n... (truncated)";
        }
        System.out.println(preview);
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");

        return new MRResult(
                "SIM-" + UUID.randomUUID().toString().substring(0, 6),
                "https://gitlab.com/simulated/merge_requests/1",
                branchName,
                "SIMULATED",
                request.mrTitle(),
                LocalDateTime.now()
        );
    }

    private String generateBranchName(String analysisId) {
        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        return "auto-fix/" + analysisId + "-" + timestamp;
    }

    // Get GitLab config status
    public GitLabConfig getConfig() {
        return new GitLabConfig(
                gitlabUrl,
                isConfigured ? "****" + gitlabToken.substring(gitlabToken.length() - 4) : "NOT_SET",
                projectId,
                defaultBranch
        );
    }


    // List all Java files in repository
    public java.util.List<String> listJavaFiles() {
        if (!isConfigured) {
            return java.util.List.of();
        }

        try {
            java.util.List<TreeItem> items = gitLabApi.getRepositoryApi()
                    .getTree(projectId, null, defaultBranch, true);

            return items.stream()
                    .filter(item -> item.getPath().endsWith(".java"))
                    .map(TreeItem::getPath)
                    .toList();

        } catch (GitLabApiException e) {
            System.err.println("❌ Failed to list files: " + e.getMessage());
            return java.util.List.of();
        }
    }

    // Index all Java files from GitLab into CodeContextStore
    public int indexRepository(com.example.aiexperiments.loganalyzer.CodeContextStore codeStore) {
        if (!isConfigured) {
            System.out.println("⚠️ GitLab not configured - cannot index");
            return 0;
        }

        System.out.println("📥 Indexing repository from GitLab...");

        java.util.List<String> javaFiles = listJavaFiles();
        int indexed = 0;

        for (String filePath : javaFiles) {
            String content = readFileContent(filePath);
            if (content != null) {
                String fileName = filePath.substring(filePath.lastIndexOf("/") + 1);
                codeStore.addCodeFile(new com.example.aiexperiments.loganalyzer.LogAnalyzerModels.CodeFile(
                        fileName,
                        filePath,
                        content,
                        "java"
                ));
                indexed++;
                System.out.println("   ✓ Indexed: " + filePath);
            }
        }

        System.out.println("✅ Indexed " + indexed + " files from GitLab");
        return indexed;
    }

    // Read file content from GitLab
    public String readFileContent(String filePath) {
        if (!isConfigured) {
            System.out.println("⚠️ GitLab not configured - cannot read files");
            return null;
        }

        try {
            RepositoryFile file = gitLabApi.getRepositoryFileApi()
                    .getFile(projectId, filePath, defaultBranch);

            // Content is base64 encoded
            byte[] decodedBytes = java.util.Base64.getDecoder()
                    .decode(file.getContent());
            return new String(decodedBytes, java.nio.charset.StandardCharsets.UTF_8);

        } catch (GitLabApiException e) {
            System.err.println("❌ Failed to read file: " + filePath + " - " + e.getMessage());
            return null;
        }
    }

}