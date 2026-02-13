package com.example.aiexperiments.service;

import com.example.aiexperiments.model.InterviewModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InterviewService {

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    // Session storage (in production, use Redis or Database)
    private final Map<String, InterviewSession> sessions = new ConcurrentHashMap<>();

    public InterviewService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = new ObjectMapper();
    }

    private static final String INTERVIEWER_SYSTEM_PROMPT = """
        You are an expert technical interviewer with 15 years of experience 
        at top tech companies like Google, Amazon, and Microsoft.
        
        Your role:
        - Generate relevant, insightful interview questions
        - Questions should match the candidate's experience level
        - Mix technical depth with practical scenarios
        - Be fair but thorough
        
        Experience level guidelines:
        - Junior (0-2 years): Focus on fundamentals, learning ability
        - Mid (2-5 years): Focus on implementation, best practices
        - Senior (5+ years): Focus on architecture, trade-offs, leadership
        
        Always respond in valid JSON format as specified.
        """;

    // ===== START INTERVIEW =====
    public StartInterviewResponse startInterview(StartInterviewRequest request) {

        // Generate session ID
        String sessionId = UUID.randomUUID().toString().substring(0, 8);

        // Generate questions
        List<InterviewQuestion> questions = generateQuestions(request);

        // Create session
        InterviewSession session = new InterviewSession();
        session.setSessionId(sessionId);
        session.setCandidateName(request.candidateName());
        session.setRole(request.role());
        session.setExperienceLevel(request.experienceLevel());
        session.setSkills(request.skills());
        session.setAllQuestions(questions);

        // Store session
        sessions.put(sessionId, session);

        System.out.println("Started interview session: " + sessionId +
                " for " + request.candidateName());

        return new StartInterviewResponse(
                sessionId,
                request.candidateName(),
                request.role(),
                questions.size(),
                "Interview started! Use /next-question to get the first question."
        );
    }

    // ===== GET NEXT QUESTION =====
    public NextQuestionResponse getNextQuestion(String sessionId) {

        InterviewSession session = sessions.get(sessionId);

        if (session == null) {
            throw new RuntimeException("Session not found: " + sessionId);
        }

        if (session.isComplete()) {
            throw new RuntimeException("Interview already complete. Use /complete to get final report.");
        }

        InterviewQuestion currentQuestion = session.getCurrentQuestion();
        int totalQuestions = session.getAllQuestions().size();
        int currentNumber = session.getCurrentQuestionIndex() + 1;

        return new NextQuestionResponse(
                sessionId,
                currentNumber,
                totalQuestions,
                currentQuestion,
                currentNumber == totalQuestions
        );
    }

    // ===== SUBMIT ANSWER =====
    public SubmitAnswerResponse submitAnswer(SubmitAnswerRequest request) {

        InterviewSession session = sessions.get(request.sessionId());

        if (session == null) {
            throw new RuntimeException("Session not found: " + request.sessionId());
        }

        if (session.isComplete()) {
            throw new RuntimeException("Interview already complete.");
        }

        InterviewQuestion currentQuestion = session.getCurrentQuestion();

        // Evaluate answer with AI
        AnswerEvaluation evaluation = evaluateAnswer(
                currentQuestion,
                request.candidateAnswer(),
                session.getExperienceLevel()
        );

        // Store evaluation
        session.addCompletedAnswer(evaluation);

        int completed = session.getCompletedAnswers().size();
        int total = session.getAllQuestions().size();
        boolean isComplete = session.isComplete();

        String message = isComplete
                ? "Interview complete! Use /complete to get final report."
                : "Answer recorded. Use /next-question for question " + (completed + 1);

        return new SubmitAnswerResponse(
                request.sessionId(),
                evaluation,
                completed,
                total,
                isComplete,
                message
        );
    }

    // ===== COMPLETE INTERVIEW =====
    public FinalReportResponse completeInterview(String sessionId) {

        InterviewSession session = sessions.get(sessionId);

        if (session == null) {
            throw new RuntimeException("Session not found: " + sessionId);
        }

        // Calculate overall score
        int totalScore = session.getCompletedAnswers().stream()
                .mapToInt(AnswerEvaluation::score)
                .sum();
        int avgScore = session.getCompletedAnswers().isEmpty()
                ? 0
                : totalScore / session.getCompletedAnswers().size();

        // Determine recommendation
        String recommendation = determineRecommendation(avgScore);

        // Generate final assessment with AI
        String finalAssessment = generateFinalAssessment(session, avgScore);

        // Update session
        session.setStatus("COMPLETED");
        session.setEndTime(LocalDateTime.now());
        session.setOverallScore(avgScore);
        session.setRecommendation(recommendation);
        session.setFinalAssessment(finalAssessment);

        // Calculate duration
        long duration = ChronoUnit.MINUTES.between(
                session.getStartTime(),
                session.getEndTime()
        );

        return new FinalReportResponse(
                sessionId,
                session.getCandidateName(),
                session.getRole(),
                session.getExperienceLevel(),
                session.getAllQuestions().size(),
                avgScore,
                recommendation,
                finalAssessment,
                session.getCompletedAnswers(),
                duration
        );
    }

    // ===== GET SESSION STATUS =====
    public InterviewSession getSession(String sessionId) {
        InterviewSession session = sessions.get(sessionId);
        if (session == null) {
            throw new RuntimeException("Session not found: " + sessionId);
        }
        return session;
    }

    // ===== HELPER METHODS =====

    private List<InterviewQuestion> generateQuestions(StartInterviewRequest request) {

        String userPrompt = """
            Generate %d interview questions for:
            
            Role: %s
            Experience Level: %s
            Skills to assess: %s
            
            Question mix:
            - 60%% Technical
            - 25%% Problem Solving
            - 15%% Behavioral
            
            Respond in this exact JSON format:
            {
                "questions": [
                    {
                        "questionNumber": 1,
                        "question": "Your question here",
                        "category": "Technical",
                        "difficulty": "Medium",
                        "keyPointsToLook": ["point1", "point2"]
                    }
                ]
            }
            
            Only respond with JSON.
            """.formatted(
                request.numberOfQuestions(),
                request.role(),
                request.experienceLevel(),
                String.join(", ", request.skills())
        );

        String response = chatClient.prompt()
                .system(INTERVIEWER_SYSTEM_PROMPT)
                .user(userPrompt)
                .call()
                .content();

        return parseQuestions(response);
    }

    private AnswerEvaluation evaluateAnswer(
            InterviewQuestion question,
            String candidateAnswer,
            String experienceLevel) {

        String prompt = """
            Evaluate this interview answer:
            
            Question: %s
            Expected key points: %s
            Candidate's answer: %s
            Experience level: %s
            
            Respond in this exact JSON format:
            {
                "score": 7,
                "feedback": "Overall assessment",
                "strengths": "What was good",
                "areasToImprove": "What could be better"
            }
            
            Score 1-10. Be fair but thorough. Only respond with JSON.
            """.formatted(
                question.question(),
                String.join(", ", question.keyPointsToLook()),
                candidateAnswer,
                experienceLevel
        );

        String response = chatClient.prompt()
                .system("You are a fair technical interview evaluator.")
                .user(prompt)
                .call()
                .content();

        var parsed = parseEvaluation(response);

        return new AnswerEvaluation(
                question.questionNumber(),
                question.question(),
                candidateAnswer,
                parsed.score(),
                parsed.feedback(),
                parsed.strengths(),
                parsed.areasToImprove()
        );
    }

    private String generateFinalAssessment(InterviewSession session, int avgScore) {

        StringBuilder answersummary = new StringBuilder();
        for (AnswerEvaluation eval : session.getCompletedAnswers()) {
            answersummary.append("Q: ").append(eval.question()).append("\n");
            answersummary.append("Score: ").append(eval.score()).append("/10\n");
            answersummary.append("Feedback: ").append(eval.feedback()).append("\n\n");
        }

        String prompt = """
            Generate a final interview assessment:
            
            Candidate: %s
            Role: %s
            Experience Level: %s
            Average Score: %d/10
            
            Question Summary:
            %s
            
            Provide a professional 3-4 paragraph assessment covering:
            1. Overall impression
            2. Technical strengths
            3. Areas for growth
            4. Final recommendation with reasoning
            
            Be constructive and professional.
            """.formatted(
                session.getCandidateName(),
                session.getRole(),
                session.getExperienceLevel(),
                avgScore,
                answersummary.toString()
        );

        return chatClient.prompt()
                .system("You are a senior hiring manager writing interview feedback.")
                .user(prompt)
                .call()
                .content();
    }

    private String determineRecommendation(int avgScore) {
        if (avgScore >= 9) return "STRONG_HIRE";
        if (avgScore >= 7) return "HIRE";
        if (avgScore >= 5) return "MAYBE";
        return "NO_HIRE";
    }

    private List<InterviewQuestion> parseQuestions(String response) {
        try {
            String json = cleanJson(response);
            var node = objectMapper.readTree(json);
            var questionsNode = node.get("questions");

            List<InterviewQuestion> questions = new ArrayList<>();
            for (var q : questionsNode) {
                List<String> keyPoints = new ArrayList<>();
                if (q.has("keyPointsToLook")) {
                    for (var point : q.get("keyPointsToLook")) {
                        keyPoints.add(point.asText());
                    }
                }
                questions.add(new InterviewQuestion(
                        q.get("questionNumber").asInt(),
                        q.get("question").asText(),
                        q.get("category").asText(),
                        q.get("difficulty").asText(),
                        keyPoints
                ));
            }
            return questions;
        } catch (Exception e) {
            System.err.println("Parse error: " + e.getMessage());
            return List.of(new InterviewQuestion(
                    1, "Tell me about yourself.", "Behavioral", "Easy",
                    List.of("Communication", "Clarity")
            ));
        }
    }

    private record EvalResult(int score, String feedback, String strengths, String areasToImprove) {}

    private EvalResult parseEvaluation(String response) {
        try {
            String json = cleanJson(response);
            var node = objectMapper.readTree(json);
            return new EvalResult(
                    node.get("score").asInt(),
                    node.get("feedback").asText(),
                    node.get("strengths").asText(),
                    node.get("areasToImprove").asText()
            );
        } catch (Exception e) {
            return new EvalResult(5, "Evaluation unavailable", "N/A", "N/A");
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