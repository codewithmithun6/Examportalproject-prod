package com.exam.service;

public class ActiveQuizSessionNotFoundException extends IllegalArgumentException {
    public ActiveQuizSessionNotFoundException() {
        super("No active test is available to resume");
    }
}
