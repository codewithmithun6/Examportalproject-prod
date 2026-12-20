package com.exam.service;

import com.exam.exam.Feedback;
import com.exam.exam.FeedbackStatus;
import com.exam.feedback.FeedbackSubmissionRequest;

import java.util.List;

public interface FeedbackService {
    Feedback submit(String authenticatedUserName, FeedbackSubmissionRequest request);
    List<Feedback> getMyFeedback(String authenticatedUserName);
    List<Feedback> getAllFeedback();
    Feedback updateStatus(Long feedbackId, FeedbackStatus status);
}
