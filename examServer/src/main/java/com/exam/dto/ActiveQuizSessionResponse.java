package com.exam.dto;

import java.util.List;
import java.util.Map;

public class ActiveQuizSessionResponse {
    private Long quizId;
    private List<Long> questionIds;
    private Map<Long, String> answers;
    private long expiresAtEpochMs;

    public ActiveQuizSessionResponse() {
    }

    public ActiveQuizSessionResponse(Long quizId, List<Long> questionIds,
                                     Map<Long, String> answers, long expiresAtEpochMs) {
        this.quizId = quizId;
        this.questionIds = questionIds;
        this.answers = answers;
        this.expiresAtEpochMs = expiresAtEpochMs;
    }

    public Long getQuizId() { return quizId; }
    public void setQuizId(Long quizId) { this.quizId = quizId; }
    public List<Long> getQuestionIds() { return questionIds; }
    public void setQuestionIds(List<Long> questionIds) { this.questionIds = questionIds; }
    public Map<Long, String> getAnswers() { return answers; }
    public void setAnswers(Map<Long, String> answers) { this.answers = answers; }
    public long getExpiresAtEpochMs() { return expiresAtEpochMs; }
    public void setExpiresAtEpochMs(long expiresAtEpochMs) { this.expiresAtEpochMs = expiresAtEpochMs; }
}
