package com.example.jobautomation.job;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class JobPullService {

    private final GreenhouseBoardClient greenhouseBoardClient;
    private final JobSpyClient jobSpyClient;
    private final ProfileJobMatcher profileJobMatcher;
    private final JobEmailService jobEmailService;
    private final Set<String> emailedJobKeys = ConcurrentHashMap.newKeySet();

    public JobPullService(
            GreenhouseBoardClient greenhouseBoardClient,
            JobSpyClient jobSpyClient,
            ProfileJobMatcher profileJobMatcher,
            JobEmailService jobEmailService
    ) {
        this.greenhouseBoardClient = greenhouseBoardClient;
        this.jobSpyClient = jobSpyClient;
        this.profileJobMatcher = profileJobMatcher;
        this.jobEmailService = jobEmailService;
    }

    public JobPullResult pullAndNotify() {
        boolean greenhouseEnabled = greenhouseBoardClient.hasConfiguredBoards();
        boolean jobSpyEnabled = jobSpyClient.isEnabled();
        if (!greenhouseEnabled && !jobSpyEnabled) {
            return new JobPullResult(
                    "NO_SOURCES_CONFIGURED",
                    0,
                    List.of(),
                    "Configure Greenhouse board tokens or enable JobSpy in application-local.yml."
            );
        }

        List<JobCandidate> fetchedJobs = new ArrayList<>();
        if (greenhouseEnabled) {
            fetchedJobs.addAll(greenhouseBoardClient.fetchCandidates());
        }
        if (jobSpyEnabled) {
            fetchedJobs.addAll(jobSpyClient.fetchJobs());
        }

        Map<String, JobMatch> uniqueMatches = new LinkedHashMap<>();
        fetchedJobs.stream()
                .filter(profileJobMatcher::matches)
                .map(job -> new JobMatch(
                        job.source(),
                        job.company(),
                        job.title(),
                        job.location(),
                        job.postedAt(),
                        job.experienceRange(),
                        job.url()
                ))
                .forEach(job -> uniqueMatches.putIfAbsent(key(job), job));
        List<JobMatch> matchingJobs = List.copyOf(uniqueMatches.values());

        if (matchingJobs.isEmpty()) {
            return new JobPullResult("NO_MATCHES", fetchedJobs.size(), List.of(),
                    "No recent listings matched the configured location, experience, and profile filters.");
        }

        List<JobMatch> newJobs = matchingJobs.stream()
                .filter(job -> !emailedJobKeys.contains(key(job)))
                .toList();
        if (newJobs.isEmpty()) {
            return new JobPullResult("NO_NEW_MATCHES", fetchedJobs.size(), List.of(),
                    "All matching jobs from this poll were already emailed during this app run.");
        }

        if (!jobEmailService.isConfigured()) {
            return new JobPullResult("EMAIL_NOT_CONFIGURED", fetchedJobs.size(), newJobs,
                    "Matching jobs were found but not saved or emailed. Configure Gmail SMTP to send them.");
        }

        jobEmailService.send(newJobs);
        newJobs.stream().map(JobPullService::key).forEach(emailedJobKeys::add);
        return new JobPullResult("EMAIL_SENT", fetchedJobs.size(), newJobs,
                "The matching job list was emailed. No job records were written to a database.");
    }

    private static String key(JobMatch job) {
        return job.source() + ":" + job.url();
    }
}
