package com.talentlens.application;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ConversionRateApiTests {

    private static final Instant START = Instant.parse("2026-11-02T09:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private ApplicationStatusChangeRepository statusChangeRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private JobRepository jobRepository;

    @BeforeEach
    void clean() {
        statusChangeRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void countsTheFurthestStageEachApplicationReached() throws Exception {
        Job job = job("Backend Engineer");

        Long hired = apply("Asha Verma", job);
        history(hired, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW,
                ApplicationStatus.OFFER, ApplicationStatus.HIRED);

        Long rejected = apply("Ravi Kumar", job);
        history(rejected, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW,
                ApplicationStatus.REJECTED);

        Long screening = apply("Meera Iyer", job);
        history(screening, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING);

        Long withdrawn = apply("Kabir Shah", job);
        history(withdrawn, ApplicationStatus.APPLIED, ApplicationStatus.WITHDRAWN);

        apply("Divya Rao", job);

        Long elsewhere = apply("Neha Singh", job("Data Engineer"));
        history(elsewhere, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW,
                ApplicationStatus.OFFER);

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/conversion-rates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId", is(job.getId().intValue())))
                .andExpect(jsonPath("$.jobTitle", is("Backend Engineer")))
                .andExpect(jsonPath("$.totalApplications", is(5)))
                .andExpect(jsonPath("$.stages.APPLIED.reached", is(5)))
                .andExpect(jsonPath("$.stages.APPLIED.rate", is(100.0)))
                .andExpect(jsonPath("$.stages.SCREENING.reached", is(3)))
                .andExpect(jsonPath("$.stages.SCREENING.rate", is(60.0)))
                .andExpect(jsonPath("$.stages.INTERVIEW.reached", is(2)))
                .andExpect(jsonPath("$.stages.INTERVIEW.rate", is(40.0)))
                .andExpect(jsonPath("$.stages.OFFER.reached", is(1)))
                .andExpect(jsonPath("$.stages.OFFER.rate", is(20.0)))
                .andExpect(jsonPath("$.stages.HIRED.reached", is(1)))
                .andExpect(jsonPath("$.stages.HIRED.rate", is(20.0)));
    }

    @Test
    void roundsRatesToOneDecimal() throws Exception {
        Job job = job("Platform Engineer");

        Long moved = apply("Asha Verma", job);
        history(moved, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING);
        apply("Ravi Kumar", job);
        apply("Meera Iyer", job);

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/conversion-rates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages.SCREENING.reached", is(1)))
                .andExpect(jsonPath("$.stages.SCREENING.rate", is(33.3)));
    }

    @Test
    void listsTheForwardStagesInPipelineOrderForAJobWithoutApplications() throws Exception {
        Job job = job("Android Engineer");

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/conversion-rates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications", is(0)))
                .andExpect(content().string(containsString("\"stages\":{"
                        + "\"APPLIED\":{\"reached\":0,\"rate\":0.0},"
                        + "\"SCREENING\":{\"reached\":0,\"rate\":0.0},"
                        + "\"INTERVIEW\":{\"reached\":0,\"rate\":0.0},"
                        + "\"OFFER\":{\"reached\":0,\"rate\":0.0},"
                        + "\"HIRED\":{\"reached\":0,\"rate\":0.0}}")));
    }

    @Test
    void returnsNotFoundForAnUnknownJob() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/999999/conversion-rates")).andExpect(status().isNotFound());
    }

    private Job job(String title) {
        Job job = new Job();
        job.setTitle(title);
        job.setDescription("Java and Spring Boot");
        return jobRepository.save(job);
    }

    private Long apply(String name, Job job) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
        candidate = candidateRepository.save(candidate);
        return applicationRepository.save(new Application(candidate, job)).getId();
    }

    private void history(Long applicationId, ApplicationStatus... stages) {
        ApplicationStatus from = null;
        for (int i = 0; i < stages.length; i++) {
            statusChangeRepository.save(new ApplicationStatusChange(applicationId, from, stages[i],
                    START.plus(Duration.ofHours(i * 24L))));
            from = stages[i];
        }
    }
}
