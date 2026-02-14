package com.example.aiexperiments.config;

import com.example.aiexperiments.model.DataModels.*;
import com.example.aiexperiments.repository.InterviewRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

@Configuration
public class AIFunctionConfig {

    private final InterviewRepository repository;

    public AIFunctionConfig(InterviewRepository repository) {
        this.repository = repository;
    }

    // ===== FUNCTION 1: Get Interview Statistics =====

    public record StatsRequest(String period) {}  // "today", "week", "all"
    public record StatsResponse(
            int totalInterviews,
            int completedToday,
            double averageScore,
            int strongHires,
            int hires,
            int maybes,
            int noHires,
            String message
    ) {}

    @Bean
    @Description("Get interview statistics including total count, scores, and recommendations")
    public Function<StatsRequest, StatsResponse> getInterviewStats() {
        return request -> {
            System.out.println("🔧 AI calling getInterviewStats(" + request.period() + ")");

            InterviewStats stats = repository.getStatistics();

            return new StatsResponse(
                    stats.totalInterviews(),
                    stats.completedToday(),
                    stats.averageScore(),
                    stats.strongHires(),
                    stats.hires(),
                    stats.maybes(),
                    stats.noHires(),
                    "Statistics retrieved successfully"
            );
        };
    }

    // ===== FUNCTION 2: Search Candidates by Experience =====

    public record CandidatesByLevelRequest(String experienceLevel) {}
    public record CandidatesByLevelResponse(
            List<CandidateInfo> candidates,
            int count,
            String message
    ) {}
    public record CandidateInfo(
            String name,
            String role,
            int score,
            String recommendation
    ) {}

    @Bean
    @Description("Find candidates by experience level: Junior, Mid, or Senior")
    public Function<CandidatesByLevelRequest, CandidatesByLevelResponse> getCandidatesByLevel() {
        return request -> {
            System.out.println("🔧 AI calling getCandidatesByLevel(" + request.experienceLevel() + ")");

            List<InterviewRecord> records = repository.findByExperienceLevel(request.experienceLevel());

            List<CandidateInfo> candidates = records.stream()
                    .map(r -> new CandidateInfo(
                            r.candidateName(),
                            r.role(),
                            r.score(),
                            r.recommendation()
                    ))
                    .toList();

            return new CandidatesByLevelResponse(
                    candidates,
                    candidates.size(),
                    "Found " + candidates.size() + " " + request.experienceLevel() + " candidates"
            );
        };
    }

    // ===== FUNCTION 3: Search Candidates by Recommendation =====

    public record CandidatesByRecommendationRequest(String recommendation) {}

    @Bean
    @Description("Find candidates by recommendation: STRONG_HIRE, HIRE, MAYBE, or NO_HIRE")
    public Function<CandidatesByRecommendationRequest, CandidatesByLevelResponse> getCandidatesByRecommendation() {
        return request -> {
            System.out.println("🔧 AI calling getCandidatesByRecommendation(" + request.recommendation() + ")");

            List<InterviewRecord> records = repository.findByRecommendation(request.recommendation());

            List<CandidateInfo> candidates = records.stream()
                    .map(r -> new CandidateInfo(
                            r.candidateName(),
                            r.role(),
                            r.score(),
                            r.recommendation()
                    ))
                    .toList();

            return new CandidatesByLevelResponse(
                    candidates,
                    candidates.size(),
                    "Found " + candidates.size() + " candidates with " + request.recommendation() + " recommendation"
            );
        };
    }

    // ===== FUNCTION 4: Get Today's Interviews =====

    public record TodayRequest() {}
    public record TodayResponse(
            List<CandidateInfo> interviews,
            int count,
            String date,
            String message
    ) {}

    @Bean
    @Description("Get all interviews conducted today")
    public Function<TodayRequest, TodayResponse> getTodayInterviews() {
        return request -> {
            System.out.println("🔧 AI calling getTodayInterviews()");

            List<InterviewRecord> records = repository.findTodayInterviews();

            List<CandidateInfo> interviews = records.stream()
                    .map(r -> new CandidateInfo(
                            r.candidateName(),
                            r.role(),
                            r.score(),
                            r.recommendation()
                    ))
                    .toList();

            return new TodayResponse(
                    interviews,
                    interviews.size(),
                    LocalDate.now().format(DateTimeFormatter.ISO_DATE),
                    "Found " + interviews.size() + " interviews today"
            );
        };
    }

    // ===== FUNCTION 5: Search by Role =====

    public record RoleSearchRequest(String role) {}

    @Bean
    @Description("Search candidates by job role like Java Developer, Full Stack, Backend, etc.")
    public Function<RoleSearchRequest, CandidatesByLevelResponse> getCandidatesByRole() {
        return request -> {
            System.out.println("🔧 AI calling getCandidatesByRole(" + request.role() + ")");

            List<InterviewRecord> records = repository.findByRole(request.role());

            List<CandidateInfo> candidates = records.stream()
                    .map(r -> new CandidateInfo(
                            r.candidateName(),
                            r.role(),
                            r.score(),
                            r.recommendation()
                    ))
                    .toList();

            return new CandidatesByLevelResponse(
                    candidates,
                    candidates.size(),
                    "Found " + candidates.size() + " candidates for role: " + request.role()
            );
        };
    }
}