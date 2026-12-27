package com.example.jobautomation.job;

import java.util.List;

public record JobPullResult(
        String status,
        int sourceJobsFetched,
        List<JobMatch> matchingJobs,
        String message
) {
}
