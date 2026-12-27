package com.example.jobautomation.application;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record ApplyRequest(@NotBlank String url, Map<String, String> answers) {
}
