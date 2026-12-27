package com.example.jobautomation.application;

import java.util.List;

public record ApplyResult(
        Status status,
        String message,
        List<String> questionsNeedingYourAnswer,
        int fieldsFilled,
        boolean resumeUploaded
) {
    public enum Status {
        SUBMITTED,
        SUBMISSION_UNCONFIRMED,
        NEEDS_YOUR_INPUT
    }
}
