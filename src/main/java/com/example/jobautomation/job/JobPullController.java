package com.example.jobautomation.job;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobPullController {

    private final JobPullService jobPullService;

    public JobPullController(JobPullService jobPullService) {
        this.jobPullService = jobPullService;
    }

    @PostMapping("/pull")
    public JobPullResult pullJobs() {
        return jobPullService.pullAndNotify();
    }
}
