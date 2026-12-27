package com.example.jobautomation.job;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GreenhouseBoardClientTest {

    @Test
    void fetchesAndMapsPublicGreenhouseBoardJobs() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://boards-api.greenhouse.io/v1/boards/sample-board/jobs?content=true"))
                .andRespond(withSuccess("""
                        {
                          "jobs": [{
                            "id": 42,
                            "title": "Java Backend Engineer",
                            "location": {"name": "Bengaluru, India"},
                            "updated_at": "2026-12-27T09:00:00Z",
                            "absolute_url": "https://boards.greenhouse.io/sample/jobs/42",
                            "content": "<p>Spring Boot and Kafka</p>"
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        GreenhouseBoardClient client = new GreenhouseBoardClient(
                builder,
                "https://boards-api.greenhouse.io/v1/boards",
                "sample-board"
        );
        GreenhouseJob job = client.fetchJobs().get(0);

        assertEquals("sample-board", job.boardToken());
        assertEquals(42, job.id());
        assertEquals("Java Backend Engineer", job.title());
        assertEquals("Bengaluru, India", job.location());
        assertEquals(OffsetDateTime.of(2026, 12, 27, 9, 0, 0, 0, ZoneOffset.UTC), job.updatedAt());
        server.verify();
    }
}
