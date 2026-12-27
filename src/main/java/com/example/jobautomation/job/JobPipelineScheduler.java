package com.example.jobautomation.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "job-pipeline", name = "enabled", havingValue = "true")
public class JobPipelineScheduler {

    private static final Logger logger = LoggerFactory.getLogger(JobPipelineScheduler.class);
    private final JobPullService jobPullService;

    public JobPipelineScheduler(JobPullService jobPullService) {
        this.jobPullService = jobPullService;
    }

    @Scheduled(fixedDelayString = "${job-pipeline.poll-interval-ms:10800000}", initialDelay = 0)
    public void pollAndNotify() {
        JobPullResult result = jobPullService.pullAndNotify();
        logger.info("Job pipeline finished: status={}, fetched={}, matched={}",
                result.status(), result.sourceJobsFetched(), result.matchingJobs().size());
    }
}
