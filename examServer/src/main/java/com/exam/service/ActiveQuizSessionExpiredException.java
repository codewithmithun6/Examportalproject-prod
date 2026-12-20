package com.exam.service;

public class ActiveQuizSessionExpiredException extends IllegalArgumentException {
    public ActiveQuizSessionExpiredException() {
        super("The test time limit has expired");
    }
}
