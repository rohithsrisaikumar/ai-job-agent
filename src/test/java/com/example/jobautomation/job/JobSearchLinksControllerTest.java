package com.example.jobautomation.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JobSearchLinksController.class)
class JobSearchLinksControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void returnsProfileSearchesForAllThreePlatforms() throws Exception {
        String response = mockMvc.perform(get("/api/jobs/search-links"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode links = objectMapper.readTree(response);
        Set<String> platforms = new HashSet<>();
        boolean hasBackendSearch = false;
        boolean hasGenAiSearch = false;
        boolean hasFreshLinkedInFilter = false;
        boolean hasFreshNaukriFilter = false;

        for (JsonNode link : links) {
            platforms.add(link.path("platform").asText());
            hasBackendSearch |= link.path("query").asText().contains("Spring Boot");
            hasGenAiSearch |= link.path("query").asText().contains("RAG");

            String url = link.path("url").asText();
            hasFreshLinkedInFilter |= url.contains("f_TPR=r604800");
            hasFreshNaukriFilter |= url.contains("jobAge=7");
        }

        assertEquals(6, links.size());
        assertEquals(Set.of("LinkedIn", "Naukri", "Instahyre"), platforms);
        assertTrue(hasBackendSearch);
        assertTrue(hasGenAiSearch);
        assertTrue(hasFreshLinkedInFilter);
        assertTrue(hasFreshNaukriFilter);
    }
}
