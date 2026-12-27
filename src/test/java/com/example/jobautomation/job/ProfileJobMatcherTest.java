package com.example.jobautomation.job;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileJobMatcherTest {

    private final ProfileJobMatcher matcher = new ProfileJobMatcher(7);

    @Test
    void matchesRecentBengaluruBackendRoleUsingResumeSkills() {
        JobCandidate job = new JobCandidate(
                "greenhouse",
                "sample-board",
                "Senior Java Backend Engineer",
                "Bengaluru, India",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(1),
                "4-6 years",
                "https://boards.greenhouse.io/sample/jobs/1",
                "<p>Spring Boot and microservices experience.</p>"
        );

        assertTrue(matcher.matches(job));
    }

    @Test
    void rejectsStaleJobsAndJobsOutsideTheProfileLocation() {
        JobCandidate stale = new JobCandidate(
                "greenhouse", "sample-board", "Java Backend Engineer", "Bengaluru",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(8),
                "4-6 years",
                "https://boards.greenhouse.io/sample/jobs/2", "Spring Boot"
        );
        JobCandidate elsewhere = new JobCandidate(
                "greenhouse", "sample-board", "Java Backend Engineer", "New York",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(1),
                "4-6 years",
                "https://boards.greenhouse.io/sample/jobs/3", "Spring Boot"
        );

        assertFalse(matcher.matches(stale));
        assertFalse(matcher.matches(elsewhere));
    }

    @Test
    void rejectsRolesWhoseMinimumExperienceExceedsTheResume() {
        JobCandidate tooSenior = new JobCandidate(
                "naukri",
                "EPAM",
                "Senior Java Backend Engineer",
                "Bengaluru, India",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(1),
                "8-13 Years",
                "https://www.naukri.com/job-listings-java-8-to-13-years",
                "Java and Spring Boot"
        );

        assertFalse(matcher.matches(tooSenior));
    }

    @Test
    void rejectsGenericPythonBackendRolesWithoutProfileSkills() {
        JobCandidate unrelatedBackend = new JobCandidate(
                "naukri",
                "Example",
                "Senior Backend Developer - Python",
                "Bengaluru, India",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(1),
                "4-6 Years",
                "https://www.naukri.com/job-listings-python-backend",
                "Build APIs with Python and Django."
        );

        assertFalse(matcher.matches(unrelatedBackend));
    }
}
