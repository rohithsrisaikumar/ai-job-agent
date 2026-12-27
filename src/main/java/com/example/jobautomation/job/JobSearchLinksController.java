package com.example.jobautomation.job;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/jobs/search-links")
public class JobSearchLinksController {

    private static final String BENGALURU = "Bengaluru, India";

    @GetMapping
    public List<JobSearchLink> getSearchLinks() {
        String backendQuery = "Senior Java Backend Engineer Spring Boot Microservices";
        String genAiQuery = "GenAI Backend Engineer Python RAG LLM";

        return List.of(
                new JobSearchLink(
                        "LinkedIn",
                        "Java / Spring Boot backend",
                        backendQuery,
                        linkedInUrl(backendQuery),
                        "Bengaluru, mid-senior level, posted in the past week."
                ),
                new JobSearchLink(
                        "LinkedIn",
                        "GenAI / RAG backend",
                        genAiQuery,
                        linkedInUrl(genAiQuery),
                        "Bengaluru, mid-senior level, posted in the past week."
                ),
                new JobSearchLink(
                        "Naukri",
                        "Java / Spring Boot backend",
                        backendQuery,
                        naukriUrl("senior-java-backend-engineer-spring-boot-microservices"),
                        "Bangalore, 4+ years of experience, posted in the past 7 days."
                ),
                new JobSearchLink(
                        "Naukri",
                        "GenAI / RAG backend",
                        genAiQuery,
                        naukriUrl("genai-engineer-python-rag-llm"),
                        "Bangalore, 4+ years of experience, posted in the past 7 days."
                ),
                new JobSearchLink(
                        "Instahyre",
                        "Java / Spring Boot backend",
                        backendQuery,
                        "https://www.instahyre.com/search-jobs/",
                        "Open the search page and enter the query and Bengaluru location; sign-in may be required."
                ),
                new JobSearchLink(
                        "Instahyre",
                        "GenAI / RAG backend",
                        genAiQuery,
                        "https://www.instahyre.com/search-jobs/",
                        "Open the search page and enter the query and Bengaluru location; sign-in may be required."
                )
        );
    }

    private String linkedInUrl(String query) {
        return UriComponentsBuilder.fromUriString("https://www.linkedin.com/jobs/search/")
                .queryParam("keywords", query)
                .queryParam("location", BENGALURU)
                .queryParam("f_TPR", "r604800")
                .queryParam("f_E", "4")
                .build()
                .encode()
                .toUriString();
    }

    private String naukriUrl(String slug) {
        return UriComponentsBuilder.fromUriString("https://www.naukri.com/{slug}-jobs-in-bangalore")
                .queryParam("experience", "4")
                .queryParam("jobAge", "7")
                .buildAndExpand(slug)
                .encode()
                .toUriString();
    }
}
