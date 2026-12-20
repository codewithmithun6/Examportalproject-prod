package com.exam.service;

import com.exam.dto.ActiveQuizAnswersRequest;
import com.exam.dto.ActiveQuizQuestionResponse;
import com.exam.dto.ActiveQuizSessionRequest;
import com.exam.dto.ActiveQuizSessionResponse;

import java.util.List;

public interface ActiveQuizSessionService {
    ActiveQuizSessionResponse startOrResume(String username, Long quizId, ActiveQuizSessionRequest request);
    ActiveQuizSessionResponse getActiveSession(String username, Long quizId);
    List<ActiveQuizSessionResponse> getActiveSessions(String username);
    List<ActiveQuizQuestionResponse> getSessionQuestions(String username, Long quizId);
    ActiveQuizSessionResponse saveAnswers(String username, Long quizId, ActiveQuizAnswersRequest request);
    void clearSession(String username, Long quizId);
}
