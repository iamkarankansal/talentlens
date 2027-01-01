package com.talentlens.matching;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class MinScoreFilterApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private EmbeddingStore embeddingStore;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    private Long jobId;
    private Long exact;
    private Long close;

    @BeforeEach
    void setUp() {
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
        jobId = job(new float[] {1f, 0f});
        exact = candidate("Exact", "exact@example.com", new float[] {1f, 0f});
        close = candidate("Close", "close@example.com", new float[] {1f, 1f});
        candidate("Far", "far@example.com", new float[] {0f, 1f});
    }

    @Test
    void keepsOnlyMatchesAtOrAboveTheMinimumScore() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches").param("minScore", "0.5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidatesConsidered", is(3)))
                .andExpect(jsonPath("$.matches", hasSize(2)))
                .andExpect(jsonPath("$.matches[0].rank", is(1)))
                .andExpect(jsonPath("$.matches[0].candidateId", is(exact.intValue())))
                .andExpect(jsonPath("$.matches[1].rank", is(2)))
                .andExpect(jsonPath("$.matches[1].candidateId", is(close.intValue())));
        verifyNoInteractions(embeddingModel);
    }

    @Test
    void includesAMatchScoringExactlyTheMinimum() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches").param("minScore", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches", hasSize(1)))
                .andExpect(jsonPath("$.matches[0].candidateId", is(exact.intValue())));
    }

    @Test
    void withoutAMinimumEveryRankedCandidateIsReturned() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches", hasSize(3)));
    }

    @Test
    void appliesTheMinimumToTheCsvExport() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches/export").param("minScore", "0.9"))
                .andExpect(status().isOk())
                .andExpect(content().string("rank,candidateId,fullName,headline,score\r\n"
                        + "1," + exact + ",Exact,Engineer,1.0\r\n"));
    }

    @Test
    void rejectsAMinimumOutsideTheScoreRange() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches").param("minScore", "1.5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("minScore must be between -1 and 1")));
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches/export").param("minScore", "-2"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches").param("minScore", "high"))
                .andExpect(status().isBadRequest());
    }

    private Long job(float[] vector) {
        Job job = new Job();
        job.setTitle("Backend Engineer");
        job.setDescription("Build APIs in Java");
        Long id = jobRepository.save(job).getId();
        embeddingStore.save(EmbeddingTarget.JOB, id, vector, Instant.now());
        return id;
    }

    private Long candidate(String name, String email, float[] vector) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(email);
        candidate.setResumeText("Java and Spring Boot");
        candidate.setProfile("Engineer", 5.0, List.of("Java"), Instant.now());
        Long id = candidateRepository.save(candidate).getId();
        embeddingStore.save(EmbeddingTarget.CANDIDATE, id, vector, Instant.now());
        return id;
    }
}
