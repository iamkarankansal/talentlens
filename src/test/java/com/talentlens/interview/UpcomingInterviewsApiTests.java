package com.talentlens.interview;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

@SpringBootTest
@AutoConfigureMockMvc
class UpcomingInterviewsApiTests {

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

    private Instant base;

    @BeforeEach
    void clean() {
        interviewRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
        base = Instant.now().truncatedTo(ChronoUnit.HOURS);
    }

    @Test
    void listsScheduledInterviewsFromNowForThirtyDaysByDefault() throws Exception {
        Long first = apply("asha.verma@example.com");
        Long second = apply("vikram.rao@example.com");
        save(first, base.minus(2, ChronoUnit.HOURS), "Priya Nair");
        Long tomorrow = save(second, base.plus(1, ChronoUnit.DAYS), "Rahul Mehta");
        Long nextWeek = save(first, base.plus(7, ChronoUnit.DAYS), "Priya Nair");
        save(first, base.plus(40, ChronoUnit.DAYS), "Priya Nair");
        Interview cancelled = interviewRepository.findById(save(second, base.plus(2, ChronoUnit.DAYS), "Priya Nair"))
                .orElseThrow();
        cancelled.cancel();
        interviewRepository.save(cancelled);

        mockMvc.perform(get("/api/v1/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", contains(tomorrow.intValue(), nextWeek.intValue())))
                .andExpect(jsonPath("$[0].applicationId", is(second.intValue())))
                .andExpect(jsonPath("$[0].status", is("SCHEDULED")));
    }

    @Test
    void filtersByInterviewerAndDateRange() throws Exception {
        Long id = apply("asha.verma@example.com");
        Long past = save(id, base.minus(3, ChronoUnit.DAYS), "Priya Nair");
        Long soon = save(id, base.plus(1, ChronoUnit.DAYS), "Priya Nair");
        save(id, base.plus(1, ChronoUnit.DAYS), "Rahul Mehta");
        Long later = save(id, base.plus(5, ChronoUnit.DAYS), "Priya Nair");

        mockMvc.perform(get("/api/v1/interviews").param("interviewer", "  priya NAIR "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(soon.intValue(), later.intValue())));

        mockMvc.perform(get("/api/v1/interviews").param("interviewer", "Priya Nair")
                        .param("from", base.minus(7, ChronoUnit.DAYS).toString())
                        .param("to", base.plus(5, ChronoUnit.DAYS).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(past.intValue(), soon.intValue())));

        mockMvc.perform(get("/api/v1/interviews")
                        .param("from", base.plus(1, ChronoUnit.DAYS).toString())
                        .param("to", base.plus(2, ChronoUnit.DAYS).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].interviewer", contains("Priya Nair", "Rahul Mehta")));

        mockMvc.perform(get("/api/v1/interviews").param("interviewer", "Nobody"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsInvalidRanges() throws Exception {
        mockMvc.perform(get("/api/v1/interviews")
                        .param("from", base.toString())
                        .param("to", base.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("to must be after from")));
        mockMvc.perform(get("/api/v1/interviews")
                        .param("from", base.toString())
                        .param("to", base.plus(91, ChronoUnit.DAYS).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("The date range can be at most 90 days")));
        mockMvc.perform(get("/api/v1/interviews").param("from", "next tuesday"))
                .andExpect(status().isBadRequest());
    }

    private Long save(Long applicationId, Instant startsAt, String interviewer) {
        return interviewRepository.save(new Interview(applicationId, startsAt, 60, interviewer, InterviewMode.VIDEO))
                .getId();
    }

    private Long apply(String email) throws Exception {
        Candidate candidate = new Candidate();
        candidate.setFullName("Asha Verma");
        candidate.setEmail(email);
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
