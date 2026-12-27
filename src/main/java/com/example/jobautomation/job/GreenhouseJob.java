package com.example.jobautomation.job;

import java.time.OffsetDateTime;

public record GreenhouseJob(
        String boardToken,
        long id,
        String title,
        String location,
        OffsetDateTime updatedAt,
        String url,
        String description
) {
}
