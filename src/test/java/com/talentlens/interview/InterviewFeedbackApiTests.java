package com.talentlens.interview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentlens.application.ApplicationRepository;
import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class InterviewFeedbackApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private JobRepository jobRepository;

    @BeforeEach
    void clean() {
        interviewRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void recordsAndReplacesFeedbackOnAHeldInterview() throws Exception {
        Long applicationId = apply();
        Long interviewId = pastInterview(applicationId);

        mockMvc.perform(get("/api/v1/applications/" + applicationId + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].feedback", nullValue()));

        mockMvc.perform(feedback(interviewId,
                        "{\"rating\":4,\"recommendation\":\"YES\",\"comments\":\"  Solid Spring Boot answers  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(interviewId.intValue())))
                .andExpect(jsonPath("$.feedback.rating", is(4)))
                .andExpect(jsonPath("$.feedback.recommendation", is("YES")))
                .andExpect(jsonPath("$.feedback.comments", is("Solid Spring Boot answers")))
                .andExpect(jsonPath("$.feedback.recordedAt", notNullValue()));

        mockMvc.perform(feedback(interviewId, "{\"rating\":2,\"recommendation\":\"NO\",\"comments\":\" \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedback.rating", is(2)))
                .andExpect(jsonPath("$.feedback.recommendation", is("NO")))
                .andExpect(jsonPath("$.feedback.comments", nullValue()));

        mockMvc.perform(get("/api/v1/applications/" + applicationId + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].feedback.rating", is(2)))
                .andExpect(jsonPath("$[0].feedback.recommendation", is("NO")));
        Interview stored = interviewRepository.findById(interviewId).orElseThrow();
        assertThat(stored.getFeedbackRating()).isEqualTo(2);
        assertThat(stored.getFeedbackRecommendation()).isEqualTo(HireRecommendation.NO);
    }

    @Test
    void rejectsInvalidFeedback() throws Exception {
        Long interviewId = pastInterview(apply());

        mockMvc.perform(feedback(interviewId, "{\"rating\":0,\"recommendation\":\"YES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.rating", is("rating must be between 1 and 5")));
        mockMvc.perform(feedback(interviewId, "{\"rating\":6,\"recommendation\":\"YES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.rating", is("rating must be between 1 and 5")));
        mockMvc.perform(feedback(interviewId, "{\"recommendation\":\"YES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.rating", is("rating is required")));
        mockMvc.perform(feedback(interviewId, "{\"rating\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.recommendation", is("recommendation is required")));
        mockMvc.perform(feedback(interviewId, "{\"rating\":3,\"recommendation\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(feedback(interviewId,
                        "{\"rating\":3,\"recommendation\":\"YES\",\"comments\":\"" + "x".repeat(2001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.comments", is("comments must be at most 2000 characters")));

        assertThat(interviewRepository.findById(interviewId).orElseThrow().getFeedbackRating()).isNull();
    }

    @Test
    void refusesFeedbackOnFutureCancelledAndUnknownInterviews() throws Exception {
        Long applicationId = apply();
        Instant future = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        String body = mockMvc.perform(post("/api/v1/applications/" + applicationId + "/interviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"" + future + "\",\"durationMinutes\":60,"
                                + "\"interviewer\":\"Priya Nair\",\"mode\":\"VIDEO\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long upcomingId = objectMapper.readTree(body).get("id").asLong();

        mockMvc.perform(feedback(upcomingId, "{\"rating\":5,\"recommendation\":\"STRONG_YES\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("Interview " + upcomingId
                        + " has not started yet and cannot get feedback")));

        Long heldId = pastInterview(applicationId);
        Interview held = interviewRepository.findById(heldId).orElseThrow();
        held.cancel();
        interviewRepository.save(held);
        mockMvc.perform(feedback(heldId, "{\"rating\":5,\"recommendation\":\"STRONG_YES\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(feedback(999999L, "{\"rating\":5,\"recommendation\":\"STRONG_YES\"}"))
                .andExpect(status().isNotFound());
    }

    private Long pastInterview(Long applicationId) {
        Instant start = Instant.now().minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
        return interviewRepository.save(new Interview(applicationId, start, 60, "Priya Nair", InterviewMode.VIDEO))
                .getId();
    }

    private RequestBuilder feedback(Long interviewId, String json) {
        return put("/api/v1/interviews/" + interviewId + "/feedback").contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    private Long apply() throws Exception {
        Candidate candidate = new Candidate();
        candidate.setFullName("Asha Verma");
        candidate.setEmail("asha.verma@example.com");
        candidate = candidateRepository.save(candidate);

        Job job = new Job();
        job.setTitle("Backend Engineer");
        job.setDescription("Java and Spring Boot");
        job = jobRepository.save(job);

        String body = mockMvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidate.getId() + ",\"jobId\":" + job.getId() + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }
}
