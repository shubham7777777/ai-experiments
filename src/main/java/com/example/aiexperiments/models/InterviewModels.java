package com.example.aiexperiments.model;

import java.time.LocalDateTime;
import java.util.List;

public class InterviewModels {

    // ===== REQUEST MODELS =====

    public record StartInterviewRequest(
            String candidateName,
            String role,
            String experienceLevel,
            List<String> skills,
            int numberOfQuestions
    ) {}

    public record SubmitAnswerRequest(
            String sessionId,
            String candidateAnswer
    ) {}

    // ===== QUESTION & ANSWER MODELS =====

    public record InterviewQuestion(
            int questionNumber,
            String question,
            String category,
            String difficulty,
            List<String> keyPointsToLook
    ) {}

    public record AnswerEvaluation(
            int questionNumber,
            String question,
            String candidateAnswer,
            int score,
            String feedback,
            String strengths,
            String areasToImprove
    ) {}

    // ===== SESSION MODEL =====

    public static class InterviewSession {
        private String sessionId;
        private String candidateName;
        private String role;
        private String experienceLevel;
        private List<String> skills;
        private List<InterviewQuestion> allQuestions;
        private List<AnswerEvaluation> completedAnswers;
        private int currentQuestionIndex;
        private String status; // "IN_PROGRESS", "COMPLETED"
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String finalAssessment;
        private int overallScore;
        private String recommendation; // "STRONG_HIRE", "HIRE", "MAYBE", "NO_HIRE"

        // Constructor
        public InterviewSession() {
            this.completedAnswers = new java.util.ArrayList<>();
            this.currentQuestionIndex = 0;
            this.status = "IN_PROGRESS";
            this.startTime = LocalDateTime.now();
        }

        // Getters and Setters
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }

        public String getCandidateName() { return candidateName; }
        public void setCandidateName(String candidateName) { this.candidateName = candidateName; }

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }

        public String getExperienceLevel() { return experienceLevel; }
        public void setExperienceLevel(String experienceLevel) { this.experienceLevel = experienceLevel; }

        public List<String> getSkills() { return skills; }
        public void setSkills(List<String> skills) { this.skills = skills; }

        public List<InterviewQuestion> getAllQuestions() { return allQuestions; }
        public void setAllQuestions(List<InterviewQuestion> allQuestions) { this.allQuestions = allQuestions; }

        public List<AnswerEvaluation> getCompletedAnswers() { return completedAnswers; }
        public void setCompletedAnswers(List<AnswerEvaluation> completedAnswers) { this.completedAnswers = completedAnswers; }

        public int getCurrentQuestionIndex() { return currentQuestionIndex; }
        public void setCurrentQuestionIndex(int currentQuestionIndex) { this.currentQuestionIndex = currentQuestionIndex; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

        public String getFinalAssessment() { return finalAssessment; }
        public void setFinalAssessment(String finalAssessment) { this.finalAssessment = finalAssessment; }

        public int getOverallScore() { return overallScore; }
        public void setOverallScore(int overallScore) { this.overallScore = overallScore; }

        public String getRecommendation() { return recommendation; }
        public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

        // Helper methods
        public InterviewQuestion getCurrentQuestion() {
            if (currentQuestionIndex < allQuestions.size()) {
                return allQuestions.get(currentQuestionIndex);
            }
            return null;
        }

        public boolean isComplete() {
            return currentQuestionIndex >= allQuestions.size();
        }

        public void addCompletedAnswer(AnswerEvaluation evaluation) {
            this.completedAnswers.add(evaluation);
            this.currentQuestionIndex++;
        }
    }

    // ===== RESPONSE MODELS =====

    public record StartInterviewResponse(
            String sessionId,
            String candidateName,
            String role,
            int totalQuestions,
            String message
    ) {}

    public record NextQuestionResponse(
            String sessionId,
            int questionNumber,
            int totalQuestions,
            InterviewQuestion question,
            boolean isLastQuestion
    ) {}

    public record SubmitAnswerResponse(
            String sessionId,
            AnswerEvaluation evaluation,
            int questionsCompleted,
            int totalQuestions,
            boolean interviewComplete,
            String message
    ) {}

    public record FinalReportResponse(
            String sessionId,
            String candidateName,
            String role,
            String experienceLevel,
            int totalQuestions,
            int overallScore,
            String recommendation,
            String finalAssessment,
            List<AnswerEvaluation> allEvaluations,
            long durationMinutes
    ) {}
}