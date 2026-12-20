package com.exam.dto;

import java.util.Map;

public class ActiveQuizAnswersRequest {
    private Map<Long, String> answers;

    public Map<Long, String> getAnswers() { return answers; }
    public void setAnswers(Map<Long, String> answers) { this.answers = answers; }
}
