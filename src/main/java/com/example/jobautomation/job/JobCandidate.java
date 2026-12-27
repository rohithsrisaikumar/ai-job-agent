package com.example.jobautomation.job;

import java.time.OffsetDateTime;

public record JobCandidate(
        String source,
        String company,
        String title,
        String location,
        OffsetDateTime postedAt,
        String experienceRange,
        String url,
        String description
) {
}
