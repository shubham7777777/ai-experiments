package com.example.aiexperiments.repository;

import com.example.aiexperiments.model.DataModels.*;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Repository
public class InterviewRepository {

    // Simulated database (in real app, use JPA/MongoDB)
    private final List<InterviewRecord> interviewDatabase;

    public InterviewRepository() {
        // Initialize with sample data
        this.interviewDatabase = createSampleData();
    }

    // Get all interviews
    public List<InterviewRecord> findAll() {
        return new ArrayList<>(interviewDatabase);
    }

    // Get interviews by date range
    public List<InterviewRecord> findByDateRange(LocalDate startDate, LocalDate endDate) {
        return interviewDatabase.stream()
                .filter(r -> {
                    LocalDate date = r.interviewDate().toLocalDate();
                    return !date.isBefore(startDate) && !date.isAfter(endDate);
                })
                .collect(Collectors.toList());
    }

    // Get interviews by experience level
    public List<InterviewRecord> findByExperienceLevel(String level) {
        return interviewDatabase.stream()
                .filter(r -> r.experienceLevel().equalsIgnoreCase(level))
                .collect(Collectors.toList());
    }

    // Get interviews by recommendation
    public List<InterviewRecord> findByRecommendation(String recommendation) {
        return interviewDatabase.stream()
                .filter(r -> r.recommendation().equalsIgnoreCase(recommendation))
                .collect(Collectors.toList());
    }

    // Get interviews by role
    public List<InterviewRecord> findByRole(String role) {
        return interviewDatabase.stream()
                .filter(r -> r.role().toLowerCase().contains(role.toLowerCase()))
                .collect(Collectors.toList());
    }

    // Get today's interviews
    public List<InterviewRecord> findTodayInterviews() {
        LocalDate today = LocalDate.now();
        return findByDateRange(today, today);
    }

    // Get statistics
    public InterviewStats getStatistics() {
        List<InterviewRecord> today = findTodayInterviews();

        long strongHires = interviewDatabase.stream()
                .filter(r -> "STRONG_HIRE".equals(r.recommendation()))
                .count();
        long hires = interviewDatabase.stream()
                .filter(r -> "HIRE".equals(r.recommendation()))
                .count();
        long maybes = interviewDatabase.stream()
                .filter(r -> "MAYBE".equals(r.recommendation()))
                .count();
        long noHires = interviewDatabase.stream()
                .filter(r -> "NO_HIRE".equals(r.recommendation()))
                .count();

        double avgScore = interviewDatabase.stream()
                .mapToInt(InterviewRecord::score)
                .average()
                .orElse(0.0);

        return new InterviewStats(
                interviewDatabase.size(),
                today.size(),
                Math.round(avgScore * 10.0) / 10.0,
                (int) strongHires,
                (int) hires,
                (int) maybes,
                (int) noHires
        );
    }

    // Add new interview
    public void addInterview(InterviewRecord record) {
        interviewDatabase.add(record);
    }

    // Create sample data
    private List<InterviewRecord> createSampleData() {
        List<InterviewRecord> data = new ArrayList<>();

        // Today's interviews
        data.add(new InterviewRecord(
                "abc123", "Rahul Kumar", "Senior Java Developer", "Senior",
                8, "STRONG_HIRE", LocalDateTime.now().minusHours(2), "COMPLETED"
        ));
        data.add(new InterviewRecord(
                "def456", "Priya Sharma", "Full Stack Developer", "Mid",
                7, "HIRE", LocalDateTime.now().minusHours(4), "COMPLETED"
        ));
        data.add(new InterviewRecord(
                "ghi789", "Amit Patel", "Backend Developer", "Junior",
                5, "MAYBE", LocalDateTime.now().minusHours(6), "COMPLETED"
        ));

        // Yesterday's interviews
        data.add(new InterviewRecord(
                "jkl012", "Sneha Reddy", "Senior Java Developer", "Senior",
                9, "STRONG_HIRE", LocalDateTime.now().minusDays(1), "COMPLETED"
        ));
        data.add(new InterviewRecord(
                "mno345", "Vikram Singh", "Java Developer", "Mid",
                4, "NO_HIRE", LocalDateTime.now().minusDays(1), "COMPLETED"
        ));

        // Last week's interviews
        data.add(new InterviewRecord(
                "pqr678", "Ananya Iyer", "Full Stack Developer", "Senior",
                8, "HIRE", LocalDateTime.now().minusDays(3), "COMPLETED"
        ));
        data.add(new InterviewRecord(
                "stu901", "Karthik Nair", "Backend Developer", "Junior",
                6, "MAYBE", LocalDateTime.now().minusDays(5), "COMPLETED"
        ));
        data.add(new InterviewRecord(
                "vwx234", "Deepa Menon", "Senior Architect", "Senior",
                9, "STRONG_HIRE", LocalDateTime.now().minusDays(7), "COMPLETED"
        ));

        return data;
    }
}