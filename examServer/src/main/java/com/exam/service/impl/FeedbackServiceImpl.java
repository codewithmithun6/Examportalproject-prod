package com.exam.service.impl;

import com.exam.exam.Feedback;
import com.exam.exam.FeedbackCategory;
import com.exam.exam.FeedbackStatus;
import com.exam.exam.QuizAttempt;
import com.exam.feedback.FeedbackSubmissionRequest;
import com.exam.model.User;
import com.exam.repository.FeedbackRepository;
import com.exam.repository.QuizAttemptRepository;
import com.exam.repository.UserRepository;
import com.exam.service.FeedbackService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class FeedbackServiceImpl implements FeedbackService {
    private static final int MIN_MESSAGE_LENGTH = 10;
    private static final int MAX_MESSAGE_LENGTH = 2000;

    private final FeedbackRepository feedbackRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final UserRepository userRepository;

    public FeedbackServiceImpl(FeedbackRepository feedbackRepository,
                               QuizAttemptRepository quizAttemptRepository,
                               UserRepository userRepository) {
        this.feedbackRepository = feedbackRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.userRepository = userRepository;
    }

    @Override
    public Feedback submit(String authenticatedUserName, FeedbackSubmissionRequest request) {
        if (request == null || request.getCategory() == null) {
            throw new IllegalArgumentException("Select a feedback category");
        }
        if (request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        boolean examFeedback = request.getCategory() == FeedbackCategory.EXAM_EXPERIENCE;
        if (examFeedback != (request.getAttemptId() != null)) {
            throw new IllegalArgumentException("Exam feedback must be linked to a completed attempt");
        }

        String message = request.getMessage() == null ? "" : request.getMessage().trim();
        if (message.length() < MIN_MESSAGE_LENGTH || message.length() > MAX_MESSAGE_LENGTH) {
            throw new IllegalArgumentException("Feedback must be between 10 and 2000 characters");
        }

        User user = userRepository.findByUserName(authenticatedUserName);
        if (user == null) {
            throw new IllegalArgumentException("Authenticated user account was not found");
        }

        QuizAttempt attempt = null;
        if (examFeedback) {
            attempt = quizAttemptRepository.findById(request.getAttemptId())
                    .orElseThrow(() -> new IllegalArgumentException("Quiz attempt was not found"));
            if (!user.getId().equals(attempt.getUserId())) {
                throw new IllegalArgumentException("Quiz attempt does not belong to the authenticated user");
            }

            Feedback previousFeedback = feedbackRepository.findByAttemptId(request.getAttemptId()).orElse(null);
            if (previousFeedback != null) {
                return previousFeedback;
            }
        }

        Feedback feedback = new Feedback();
        feedback.setUserId(user.getId());
        feedback.setUserName(user.getUserName());
        feedback.setFullName((safe(user.getFirstName()) + " " + safe(user.getLastName())).trim());
        feedback.setUserEmail(safe(user.getEmail()));
        if (attempt != null) {
            feedback.setAttemptId(attempt.getAttemptId());
            feedback.setQuizId(attempt.getQuizId());
            feedback.setQuizTitle(attempt.getQuizTitle());
        }
        feedback.setCategory(request.getCategory());
        feedback.setRating(request.getRating());
        feedback.setMessage(message);
        feedback.setStatus(FeedbackStatus.NEW);
        feedback.setSubmittedAt(LocalDateTime.now());
        return feedbackRepository.save(feedback);
    }

    @Override
    public List<Feedback> getMyFeedback(String authenticatedUserName) {
        User user = userRepository.findByUserName(authenticatedUserName);
        if (user == null) {
            throw new IllegalArgumentException("Authenticated user account was not found");
        }
        return feedbackRepository.findByUserIdOrderBySubmittedAtDesc(user.getId());
    }

    @Override
    public List<Feedback> getAllFeedback() {
        return feedbackRepository.findAllByOrderBySubmittedAtDesc();
    }

    @Override
    public Feedback updateStatus(Long feedbackId, FeedbackStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Feedback status is required");
        }
        Feedback feedback = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new IllegalArgumentException("Feedback was not found"));
        feedback.setStatus(status);
        return feedbackRepository.save(feedback);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
