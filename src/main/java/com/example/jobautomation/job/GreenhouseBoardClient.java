package com.example.jobautomation.job;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

@Component
public class GreenhouseBoardClient {

    private final RestClient restClient;
    private final String apiUrl;
    private final String configuredBoardTokens;

    public GreenhouseBoardClient(
            RestClient.Builder restClientBuilder,
            @Value("${greenhouse.api-url}") String apiUrl,
            @Value("${greenhouse.board-tokens:}") String configuredBoardTokens
    ) {
        this.restClient = restClientBuilder.build();
        this.apiUrl = apiUrl;
        this.configuredBoardTokens = configuredBoardTokens;
    }

    public boolean hasConfiguredBoards() {
        return !boardTokens().isEmpty();
    }

    public List<GreenhouseJob> fetchJobs() {
        List<String> boardTokens = boardTokens();
        if (boardTokens.isEmpty()) {
            return List.of();
        }

        return boardTokens.stream()
                .flatMap(boardToken -> fetchBoard(boardToken).stream())
                .toList();
    }

    public List<JobCandidate> fetchCandidates() {
        return fetchJobs().stream()
                .map(job -> new JobCandidate(
                        "greenhouse",
                        job.boardToken(),
                        job.title(),
                        job.location(),
                        job.updatedAt(),
                        null,
                        job.url(),
                        job.description()
                ))
                .toList();
    }

    private List<GreenhouseJob> fetchBoard(String boardToken) {
        if (!boardToken.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Invalid Greenhouse board token: " + boardToken);
        }

        String url = UriComponentsBuilder.fromUriString(apiUrl)
                .pathSegment(boardToken, "jobs")
                .queryParam("content", true)
                .build()
                .encode()
                .toUriString();

        JsonNode response = restClient.get()
                .uri(URI.create(url))
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.path("jobs").isArray()) {
            throw new IllegalStateException("Greenhouse returned an invalid jobs payload for board " + boardToken);
        }

        return java.util.stream.StreamSupport.stream(response.path("jobs").spliterator(), false)
                .map(job -> toJob(boardToken, job))
                .toList();
    }

    private GreenhouseJob toJob(String boardToken, JsonNode job) {
        String title = job.path("title").asText("");
        String url = job.path("absolute_url").asText("");
        if (title.isBlank() || url.isBlank() || !url.startsWith("https://")) {
            throw new IllegalStateException("Greenhouse returned a job with missing or invalid required fields");
        }

        String updatedAtValue = job.path("updated_at").asText("");
        OffsetDateTime updatedAt = updatedAtValue.isBlank() ? null : OffsetDateTime.parse(updatedAtValue);
        return new GreenhouseJob(
                boardToken,
                job.path("id").asLong(),
                title,
                job.path("location").path("name").asText(""),
                updatedAt,
                url,
                job.path("content").asText("")
        );
    }

    private List<String> boardTokens() {
        return Arrays.stream(configuredBoardTokens.split(","))
                .map(String::trim)
                .filter(token -> !token.isEmpty())
                .distinct()
                .toList();
    }
}
