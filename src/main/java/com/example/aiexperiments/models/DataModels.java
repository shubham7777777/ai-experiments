package com.example.aiexperiments.model;

import java.time.LocalDateTime;
import java.util.List;

public class DataModels {

    // Simulated interview record (in real app, from database)
    public record InterviewRecord(
            String sessionId,
            String candidateName,
            String role,
            String experienceLevel,
            int score,
            String recommendation,
            LocalDateTime interviewDate,
            String status
    ) {}

    // Statistics response
    public record InterviewStats(
            int totalInterviews,
            int completedToday,
            double averageScore,
            int strongHires,
            int hires,
            int maybes,
            int noHires
    ) {}

    // Candidate search result
    public record CandidateSearchResult(
            List<InterviewRecord> candidates,
            int totalFound,
            String searchCriteria
    ) {}
}