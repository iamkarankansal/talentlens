package com.talentlens.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import com.talentlens.job.JobStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "talentlens.ai.rate-limit.requests=0")
@AutoConfigureMockMvc
class BatchJobEmbeddingApiTests {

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

    @BeforeEach
    void clean() {
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void embedsOnlyOpenJobsWithoutAnEmbedding() throws Exception {
        answerWithOneVectorPerText();
        Long open = job("Backend Engineer", JobStatus.OPEN, false);
        Long alreadyEmbedded = job("Data Engineer", JobStatus.OPEN, false);
        embeddingStore.save(EmbeddingTarget.JOB, alreadyEmbedded, new float[] {9f, 9f}, Instant.now());
        Long draft = job("Designer", JobStatus.DRAFT, false);
        Long closed = job("Tester", JobStatus.CLOSED, false);
        Long deleted = job("Recruiter", JobStatus.OPEN, true);

        mockMvc.perform(post("/api/v1/jobs/embeddings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.embedded", is(1)))
                .andExpect(jsonPath("$.jobIds", contains(open.intValue())))
                .andExpect(jsonPath("$.embeddedAt", notNullValue()));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> texts = ArgumentCaptor.forClass(List.class);
        verify(embeddingModel).embed(texts.capture());
        assertThat(texts.getValue()).hasSize(1);
        assertThat(texts.getValue().get(0)).contains("Title: Backend Engineer");
        assertThat(embeddingStore.ids(EmbeddingTarget.JOB)).containsExactlyInAnyOrder(open, alreadyEmbedded);
        assertThat(embeddingStore.find(EmbeddingTarget.JOB, alreadyEmbedded))
                .hasValueSatisfying(vector -> assertThat(vector).containsExactly(9f, 9f));
        assertThat(embeddingStore.ids(EmbeddingTarget.JOB)).doesNotContain(draft, closed, deleted);
    }

    @Test
    void embedsManyJobsInOneModelCallAndThenHasNothingLeft() throws Exception {
        answerWithOneVectorPerText();
        job("Backend Engineer", JobStatus.OPEN, false);
        job("Frontend Engineer", JobStatus.OPEN, false);

        mockMvc.perform(post("/api/v1/jobs/embeddings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.embedded", is(2)))
                .andExpect(jsonPath("$.jobIds", hasSize(2)));
        mockMvc.perform(post("/api/v1/jobs/embeddings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.embedded", is(0)));

        verify(embeddingModel, times(1)).embed(anyList());
    }

    @Test
    void doesNotCallTheModelWhenNoJobNeedsAnEmbedding() throws Exception {
        job("Designer", JobStatus.DRAFT, false);

        mockMvc.perform(post("/api/v1/jobs/embeddings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.embedded", is(0)))
                .andExpect(jsonPath("$.jobIds", hasSize(0)));

        verify(embeddingModel, never()).embed(anyList());
    }

    @Test
    void storesNothingWhenTheModelFails() throws Exception {
        given(embeddingModel.embed(anyList())).willThrow(new IllegalStateException("model down"));
        job("Backend Engineer", JobStatus.OPEN, false);

        mockMvc.perform(post("/api/v1/jobs/embeddings"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", is("Embeddings are unavailable right now")));

        assertThat(embeddingStore.ids(EmbeddingTarget.JOB)).isEmpty();
    }

    private void answerWithOneVectorPerText() {
        given(embeddingModel.embed(anyList())).willAnswer(invocation -> {
            List<?> texts = invocation.getArgument(0);
            List<float[]> vectors = new ArrayList<>();
            for (int i = 0; i < texts.size(); i++) {
                vectors.add(new float[] {0.1f, i});
            }
            return vectors;
        });
    }

    private Long job(String title, JobStatus status, boolean deleted) {
        Job job = new Job();
        job.setTitle(title);
        job.setDescription("Work on the " + title + " team");
        job.setLocation("Bengaluru");
        job.setStatus(status);
        if (deleted) {
            job.setDeletedAt(Instant.now());
        }
        return jobRepository.save(job).getId();
    }
}
