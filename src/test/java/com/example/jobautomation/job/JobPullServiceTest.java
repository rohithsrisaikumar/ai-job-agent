package com.example.jobautomation.job;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JobPullServiceTest {

    @Test
    void emailsMatchingJobsOnceWithoutPersistingThem() {
        GreenhouseBoardClient client = mock(GreenhouseBoardClient.class);
        JobSpyClient jobSpyClient = mock(JobSpyClient.class);
        JobEmailService emailService = mock(JobEmailService.class);
        ProfileJobMatcher matcher = new ProfileJobMatcher(7);
        JobCandidate job = new JobCandidate(
                "naukri",
                "sample-board",
                "Java Backend Engineer",
                "Bengaluru, India",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(1),
                "4-6 years",
                "https://www.naukri.com/job-listing/42",
                "Spring Boot and Kafka"
        );
        when(client.hasConfiguredBoards()).thenReturn(true);
        when(client.fetchCandidates()).thenReturn(List.of());
        when(jobSpyClient.isEnabled()).thenReturn(true);
        when(jobSpyClient.fetchJobs()).thenReturn(List.of(job, job));
        when(emailService.isConfigured()).thenReturn(true);
        doNothing().when(emailService).send(org.mockito.ArgumentMatchers.anyList());

        JobPullService service = new JobPullService(client, jobSpyClient, matcher, emailService);
        JobPullResult firstRun = service.pullAndNotify();
        JobPullResult secondRun = service.pullAndNotify();

        assertEquals("EMAIL_SENT", firstRun.status());
        assertEquals(1, firstRun.matchingJobs().size());
        assertEquals("NO_NEW_MATCHES", secondRun.status());
        verify(emailService).send(org.mockito.ArgumentMatchers.anyList());
    }
}
