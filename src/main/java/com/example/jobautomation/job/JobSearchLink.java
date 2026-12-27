package com.example.jobautomation.job;

public record JobSearchLink(
        String platform,
        String role,
        String query,
        String url,
        String instructions
) {
}
