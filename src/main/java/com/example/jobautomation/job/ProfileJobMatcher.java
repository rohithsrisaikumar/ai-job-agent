package com.example.jobautomation.job;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ProfileJobMatcher {

    private static final int PROFILE_YEARS_EXPERIENCE = 4;
    private static final Pattern EXPERIENCE_RANGE = Pattern.compile(
            "(?i)(\\d{1,2})\\s*(?:-|to)\\s*(\\d{1,2})\\s*(?:years?|yrs?)"
    );
    private static final Pattern EXPERIENCE_MINIMUM = Pattern.compile(
            "(?i)(?:minimum\\s+|at least\\s+)?(\\d{1,2})\\s*\\+?\\s*(?:years?|yrs?)"
    );
    private static final Pattern JAVA_LANGUAGE = Pattern.compile("\\bjava\\b");
    private static final List<String> BACKEND_TERMS = List.of(
            "spring boot", "microservices", "kafka"
    );
    private static final List<String> GEN_AI_TERMS = List.of(
            "genai", "generative ai", "large language model", "llm", "rag",
            "retrieval-augmented", "vector database"
    );

    private final int freshnessDays;

    public ProfileJobMatcher(@Value("${job-pipeline.freshness-days:7}") int freshnessDays) {
        this.freshnessDays = freshnessDays;
    }

    public boolean matches(JobCandidate job) {
        if (job.postedAt() == null || job.postedAt().isBefore(
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(freshnessDays))) {
            return false;
        }

        String location = job.location() == null ? "" : job.location().toLowerCase(Locale.ROOT);
        if (!location.contains("bengaluru")
                && !location.contains("bangalore")
                && !location.contains("india")
                && !location.contains("remote")) {
            return false;
        }

        if (!fitsExperience(job)) {
            return false;
        }

        String searchableText = (job.title() + " " + (job.description() == null ? "" : job.description()))
                .toLowerCase(Locale.ROOT);
        boolean backendMatch = JAVA_LANGUAGE.matcher(searchableText).find()
                || BACKEND_TERMS.stream().anyMatch(searchableText::contains);
        boolean genAiMatch = GEN_AI_TERMS.stream().anyMatch(searchableText::contains)
                && (searchableText.contains("python") || searchableText.contains("fastapi"));
        return backendMatch || genAiMatch;
    }

    private boolean fitsExperience(JobCandidate job) {
        String structuredRange = job.experienceRange() == null ? "" : job.experienceRange();
        if (hasExperienceRange(structuredRange)) {
            return experienceRangeMatches(structuredRange);
        }

        String urlAsText = job.url() == null ? "" : job.url().replace('-', ' ');
        return experienceRangeMatches(structuredRange + " " + job.description() + " " + urlAsText);
    }

    private boolean hasExperienceRange(String value) {
        return EXPERIENCE_RANGE.matcher(value).find() || EXPERIENCE_MINIMUM.matcher(value).find();
    }

    private boolean experienceRangeMatches(String value) {
        Matcher range = EXPERIENCE_RANGE.matcher(value);
        if (range.find()) {
            int minimum = Integer.parseInt(range.group(1));
            int maximum = Integer.parseInt(range.group(2));
            return minimum <= PROFILE_YEARS_EXPERIENCE && maximum >= PROFILE_YEARS_EXPERIENCE;
        }

        Matcher minimum = EXPERIENCE_MINIMUM.matcher(value);
        return !minimum.find() || Integer.parseInt(minimum.group(1)) <= PROFILE_YEARS_EXPERIENCE;
    }
}
