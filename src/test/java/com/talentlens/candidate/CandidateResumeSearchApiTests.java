package com.talentlens.candidate;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CandidateResumeSearchApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        save("asha@example.com", "Senior engineer.\nSkills:\n\u2022 Java\n\u2022 Kafka, Node.js");
        save("ravi@example.com", "JavaScript developer who ships C++ and Kafka");
        save("meera@example.com", null);
    }

    @Test
    void matchesWholeWordsIgnoringCase() throws Exception {
        // "java" is not found inside "JavaScript".
        expectMatches("JAVA", "asha@example.com");
        expectMatches("kafka", "asha@example.com", "ravi@example.com");
        expectMatches("kaf");
    }

    @Test
    void requiresEveryWordInAnyOrder() throws Exception {
        expectMatches("kafka senior", "asha@example.com");
        expectMatches("kafka c++", "ravi@example.com");
        expectMatches("java c++");
    }

    @Test
    void matchesWordsAtTheEdgesAndAcrossPunctuation() throws Exception {
        expectMatches("senior", "asha@example.com");
        expectMatches("node.js", "asha@example.com");
        expectMatches("javascript", "ravi@example.com");
    }

    @Test
    void ignoresAQueryWithoutWords() throws Exception {
        expectMatches("  ", "asha@example.com", "ravi@example.com", "meera@example.com");
        expectMatches("%", "asha@example.com", "ravi@example.com", "meera@example.com");
    }

    @Test
    void combinesWithTheOtherFilters() throws Exception {
        mockMvc.perform(get("/api/v1/candidates").param("resumeQuery", "kafka").param("q", "ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("ravi@example.com"));
    }

    @Test
    void rejectsTooManyWords() throws Exception {
        String query = IntStream.rangeClosed(1, 21).mapToObj(i -> "word" + i).collect(Collectors.joining(" "));

        mockMvc.perform(get("/api/v1/candidates").param("resumeQuery", query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("resumeQuery must have at most 20 words"));
    }

    private void expectMatches(String resumeQuery, String... emails) throws Exception {
        mockMvc.perform(get("/api/v1/candidates").param("resumeQuery", resumeQuery))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(emails.length))
                .andExpect(jsonPath("$.content[*].email", containsInAnyOrder(emails)));
    }

    private void save(String email, String resumeText) {
        Candidate candidate = new Candidate();
        candidate.setFullName("Test Candidate");
        candidate.setEmail(email);
        candidate.setResumeText(resumeText);
        repository.save(candidate);
    }
}
