package com.example.jobautomation.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class JobSpyClient {

    private static final long PROCESS_TIMEOUT_MINUTES = 5;

    private final ObjectMapper objectMapper;
    private final String pythonExecutable;
    private final String scriptPath;
    private final String sites;
    private final boolean enabled;

    public JobSpyClient(
            ObjectMapper objectMapper,
            @Value("${jobspy.python-executable:.venv/bin/python}") String pythonExecutable,
            @Value("${jobspy.script-path:scripts/jobspy_pull.py}") String scriptPath,
            @Value("${jobspy.sites:naukri,indeed,zip_recruiter,glassdoor,seek,hellowork,bayt,bdjobs}") String sites,
            @Value("${jobspy.enabled:false}") boolean enabled
    ) {
        this.objectMapper = objectMapper;
        this.pythonExecutable = pythonExecutable;
        this.scriptPath = scriptPath;
        this.sites = sites;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public List<JobCandidate> fetchJobs() {
        if (!enabled) {
            return List.of();
        }

        Process process;
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(pythonExecutable, scriptPath)
                    .redirectError(ProcessBuilder.Redirect.INHERIT);
            processBuilder.environment().put("JOBSPY_SITES", sites);
            process = processBuilder.start();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not start JobSpy. Run `uv sync` from the project directory first.",
                    exception
            );
        }
        CompletableFuture<byte[]> output = CompletableFuture.supplyAsync(() -> {
            try {
                return process.getInputStream().readAllBytes();
            } catch (IOException exception) {
                throw new IllegalStateException("Could not read JobSpy output", exception);
            }
        });

        try {
            if (!process.waitFor(PROCESS_TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new IllegalStateException("JobSpy timed out after five minutes.");
            }
            String json = new String(output.get(15, TimeUnit.SECONDS), StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new IllegalStateException("JobSpy failed with exit code " + process.exitValue());
            }
            return parseJobs(json);
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("JobSpy was interrupted.", exception);
        } catch (ExecutionException | TimeoutException exception) {
            process.destroyForcibly();
            throw new IllegalStateException("Could not collect JobSpy results.", exception);
        }
    }

    private List<JobCandidate> parseJobs(String json) {
        try {
            JsonNode results = objectMapper.readTree(json);
            if (results == null || !results.isArray()) {
                throw new IllegalStateException("JobSpy returned an invalid JSON result.");
            }

            List<JobCandidate> jobs = new ArrayList<>();
            for (JsonNode result : results) {
                String url = result.path("url").asText("");
                String title = result.path("title").asText("");
                if (url.isBlank() || title.isBlank() || !url.startsWith("https://")) {
                    continue;
                }
                jobs.add(new JobCandidate(
                        result.path("source").asText(""),
                        result.path("company").asText(""),
                        title,
                        result.path("location").asText(""),
                        parsePostedAt(result.path("posted_at").asText("")),
                        result.path("experience_range").asText(""),
                        url,
                        result.path("description").asText("")
                ));
            }
            return jobs;
        } catch (IOException exception) {
            throw new IllegalStateException("JobSpy returned malformed JSON.", exception);
        }
    }

    private OffsetDateTime parsePostedAt(String value) {
        if (value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(value).atOffset(ZoneOffset.UTC);
            } catch (DateTimeParseException ignoredDateTime) {
                return LocalDate.parse(value).atStartOfDay().atOffset(ZoneOffset.UTC);
            }
        }
    }
}
