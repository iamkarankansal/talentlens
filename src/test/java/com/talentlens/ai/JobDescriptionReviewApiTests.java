package com.talentlens.ai;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import com.talentlens.common.AiUnavailableException;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class JobDescriptionReviewApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobRepository jobRepository;

    @MockitoBean
    private JobDescriptionReviewer reviewer;

    @Test
    void returnsTheModelsReviewOfTheDescription() throws Exception {
        Long jobId = job("Rockstar Developer", "We need a young, energetic rockstar to own stuff.");
        when(reviewer.review(anyString())).thenReturn(new JobDescriptionReview(
                "Short and vague, with wording that may put off experienced applicants.",
                List.of("\"own stuff\" does not say what the role is responsible for"),
                List.of("Required skills", "Working arrangement"),
                List.of("\"young, energetic\" suggests an age preference; use \"motivated\"")));

        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/description-review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId", is(jobId.intValue())))
                .andExpect(jsonPath("$.title", is("Rockstar Developer")))
                .andExpect(jsonPath("$.summary",
                        is("Short and vague, with wording that may put off experienced applicants.")))
                .andExpect(jsonPath("$.unclear",
                        contains("\"own stuff\" does not say what the role is responsible for")))
                .andExpect(jsonPath("$.missing", contains("Required skills", "Working arrangement")))
                .andExpect(jsonPath("$.exclusionary",
                        contains("\"young, energetic\" suggests an age preference; use \"motivated\"")));

        verify(reviewer).review(ArgumentMatchers.contains("Description: We need a young, energetic rockstar"));
    }

    @Test
    void toleratesMissingListsAndAnEmptyAnswer() throws Exception {
        Long jobId = job("Backend Engineer", "Java and Spring Boot services.");
        when(reviewer.review(anyString()))
                .thenReturn(new JobDescriptionReview("Clear.", null, Arrays.asList("Salary range", null), null));

        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/description-review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unclear", empty()))
                .andExpect(jsonPath("$.missing", contains("Salary range")))
                .andExpect(jsonPath("$.exclusionary", empty()));

        when(reviewer.review(anyString())).thenReturn(null);
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/description-review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary", nullValue()))
                .andExpect(jsonPath("$.missing", empty()));
    }

    @Test
    void returnsNotFoundForUnknownOrDeletedJobs() throws Exception {
        Job deleted = new Job();
        deleted.setTitle("Old role");
        deleted.setDescription("No longer hiring.");
        deleted.setDeletedAt(Instant.now());
        Long deletedId = jobRepository.save(deleted).getId();

        mockMvc.perform(get("/api/v1/jobs/9999/description-review"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/jobs/" + deletedId + "/description-review"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(reviewer);
    }

    @Test
    void returnsServiceUnavailableWhenTheModelFails() throws Exception {
        Long jobId = job("Data Engineer", "Pipelines in Python.");
        when(reviewer.review(anyString()))
                .thenThrow(new AiUnavailableException("Job description reviews are unavailable right now", null));

        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/description-review"))
                .andExpect(status().isServiceUnavailable());
    }

    private Long job(String title, String description) {
        Job job = new Job();
        job.setTitle(title);
        job.setDescription(description);
        return jobRepository.save(job).getId();
    }
}
