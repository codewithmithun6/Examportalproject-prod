package com.exam.controller;

import com.exam.exam.FeedbackStatus;
import com.exam.feedback.FeedbackStatusUpdateRequest;
import com.exam.feedback.FeedbackSubmissionRequest;
import com.exam.service.FeedbackService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/feedback")
@CrossOrigin("*")
public class FeedbackController {
    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public ResponseEntity<?> submitFeedback(@RequestBody FeedbackSubmissionRequest request, Principal principal) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(feedbackService.submit(principal.getName(), request));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping("/mine")
    public ResponseEntity<?> getMyFeedback(Principal principal) {
        return ResponseEntity.ok(feedbackService.getMyFeedback(principal.getName()));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/admin")
    public ResponseEntity<?> getAllFeedback() {
        return ResponseEntity.ok(feedbackService.getAllFeedback());
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @PatchMapping("/admin/{feedbackId}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Long feedbackId,
                                          @RequestBody FeedbackStatusUpdateRequest request) {
        FeedbackStatus status = request == null ? null : request.getStatus();
        if (status == null) {
            return ResponseEntity.badRequest().body("Feedback status is required");
        }
        try {
            return ResponseEntity.ok(feedbackService.updateStatus(feedbackId, status));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }
}
