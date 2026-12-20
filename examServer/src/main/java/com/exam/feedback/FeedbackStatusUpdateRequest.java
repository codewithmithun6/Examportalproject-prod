package com.exam.feedback;

import com.exam.exam.FeedbackStatus;

public class FeedbackStatusUpdateRequest {
    private FeedbackStatus status;

    public FeedbackStatus getStatus() {
        return status;
    }

    public void setStatus(FeedbackStatus status) {
        this.status = status;
    }
}
