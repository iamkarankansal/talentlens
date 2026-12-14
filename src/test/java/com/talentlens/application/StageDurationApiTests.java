package com.talentlens.application;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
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
class StageDurationApiTests {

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
    void averagesTheTimeSpentInEachStageThatApplicationsHaveLeft() throws Exception {
        Job job = job("Backend Engineer");

        Long first = apply("Asha Verma", job);
        move(first, null, ApplicationStatus.APPLIED, 0);
        move(first, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, 24);
        move(first, ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW, 72);

        Long second = apply("Ravi Kumar", job);
        move(second, null, ApplicationStatus.APPLIED, 0);
        move(second, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, 12);
        move(second, ApplicationStatus.SCREENING, ApplicationStatus.REJECTED, 36);

        Long waiting = apply("Meera Iyer", job);
        move(waiting, null, ApplicationStatus.APPLIED, 0);

        Long elsewhere = apply("Neha Singh", job("Data Engineer"));
        move(elsewhere, null, ApplicationStatus.APPLIED, 0);
        move(elsewhere, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, 100);

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/stage-durations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId", is(job.getId().intValue())))
                .andExpect(jsonPath("$.jobTitle", is("Backend Engineer")))
                .andExpect(jsonPath("$.stages.APPLIED.applications", is(2)))
                .andExpect(jsonPath("$.stages.APPLIED.averageHours", is(18.0)))
                .andExpect(jsonPath("$.stages.SCREENING.applications", is(2)))
                .andExpect(jsonPath("$.stages.SCREENING.averageHours", is(36.0)))
                .andExpect(jsonPath("$.stages.INTERVIEW.applications", is(0)))
                .andExpect(jsonPath("$.stages.INTERVIEW.averageHours", nullValue()))
                .andExpect(jsonPath("$.stages.OFFER.applications", is(0)));
    }

    @Test
    void listsOnlyTheOpenStagesInPipelineOrderForAJobWithoutApplications() throws Exception {
        Job job = job("Android Engineer");

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/stage-durations"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"stages\":{"
                        + "\"APPLIED\":{\"applications\":0,\"averageHours\":null},"
                        + "\"SCREENING\":{\"applications\":0,\"averageHours\":null},"
                        + "\"INTERVIEW\":{\"applications\":0,\"averageHours\":null},"
                        + "\"OFFER\":{\"applications\":0,\"averageHours\":null}}")));
    }

    @Test
    void returnsNotFoundForAnUnknownJob() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/999999/stage-durations")).andExpect(status().isNotFound());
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

    private void move(Long applicationId, ApplicationStatus from, ApplicationStatus to, long hoursAfterStart) {
        statusChangeRepository.save(new ApplicationStatusChange(applicationId, from, to,
                START.plus(Duration.ofHours(hoursAfterStart))));
    }
}
