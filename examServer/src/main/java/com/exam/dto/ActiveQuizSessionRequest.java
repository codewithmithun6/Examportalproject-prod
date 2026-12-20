package com.exam.dto;

import java.util.List;

public class ActiveQuizSessionRequest {
    private List<Long> questionIds;

    public List<Long> getQuestionIds() { return questionIds; }
    public void setQuestionIds(List<Long> questionIds) { this.questionIds = questionIds; }
}
