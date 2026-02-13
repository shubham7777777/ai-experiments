package com.example.aiexperiments.controller;

import com.example.aiexperiments.model.InterviewModels.*;
import com.example.aiexperiments.service.InterviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interview")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping("/health")
    public String health() {
        return "Interview AI is ready!";
    }

    // 1. Start new interview
    @PostMapping("/start")
    public ResponseEntity<StartInterviewResponse> startInterview(
            @RequestBody StartInterviewRequest request) {

        StartInterviewResponse response = interviewService.startInterview(request);
        return ResponseEntity.ok(response);
    }

    // 2. Get next question
    @GetMapping("/{sessionId}/next-question")
    public ResponseEntity<NextQuestionResponse> getNextQuestion(
            @PathVariable String sessionId) {

        try {
            NextQuestionResponse response = interviewService.getNextQuestion(sessionId);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    // 3. Submit answer
    @PostMapping("/submit-answer")
    public ResponseEntity<SubmitAnswerResponse> submitAnswer(
            @RequestBody SubmitAnswerRequest request) {

        try {
            SubmitAnswerResponse response = interviewService.submitAnswer(request);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    // 4. Complete interview & get report
    @PostMapping("/{sessionId}/complete")
    public ResponseEntity<FinalReportResponse> completeInterview(
            @PathVariable String sessionId) {

        try {
            FinalReportResponse response = interviewService.completeInterview(sessionId);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    // Get session status
    @GetMapping("/{sessionId}/status")
    public ResponseEntity<InterviewSession> getSessionStatus(
            @PathVariable String sessionId) {

        try {
            InterviewSession session = interviewService.getSession(sessionId);
            return ResponseEntity.ok(session);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}