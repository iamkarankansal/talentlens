package com.talentlens.dashboard;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.talentlens.application.Application;
import com.talentlens.application.ApplicationRepository;
import com.talentlens.application.ApplicationStatus;
import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import com.talentlens.job.JobStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private JobRepository jobRepository;

    @BeforeEach
    void clean() {
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void summarisesJobsCandidatesAndApplicationsAcrossActiveJobs() throws Exception {
        Job backend = job("Backend Engineer", JobStatus.OPEN, false);
        Job data = job("Data Engineer", JobStatus.CLOSED, false);
        job("Platform Engineer", JobStatus.DRAFT, false);
        Job deleted = job("Old Posting", JobStatus.OPEN, true);
        apply("Asha Verma", backend, ApplicationStatus.APPLIED);
        apply("Ravi Kumar", backend, ApplicationStatus.SCREENING);
        apply("Meera Iyer", data, ApplicationStatus.HIRED);
        apply("Arjun Rao", deleted, ApplicationStatus.INTERVIEW);

        mockMvc.perform(get("/api/v1/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs", is(3)))
                .andExpect(jsonPath("$.jobs.DRAFT", is(1)))
                .andExpect(jsonPath("$.jobs.OPEN", is(1)))
                .andExpect(jsonPath("$.jobs.CLOSED", is(1)))
                .andExpect(jsonPath("$.totalCandidates", is(4)))
                .andExpect(jsonPath("$.totalApplications", is(3)))
                .andExpect(jsonPath("$.stages.APPLIED", is(1)))
                .andExpect(jsonPath("$.stages.SCREENING", is(1)))
                .andExpect(jsonPath("$.stages.INTERVIEW", is(0)))
                .andExpect(jsonPath("$.stages.HIRED", is(1)));
    }

    @Test
    void listsEveryStatusWithZeroesWhenThereIsNoData() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs", is(0)))
                .andExpect(jsonPath("$.totalCandidates", is(0)))
                .andExpect(jsonPath("$.totalApplications", is(0)))
                .andExpect(content().string(containsString("\"jobs\":{\"DRAFT\":0,\"OPEN\":0,\"CLOSED\":0}")))
                .andExpect(content().string(containsString("\"stages\":{\"APPLIED\":0,\"SCREENING\":0,"
                        + "\"INTERVIEW\":0,\"OFFER\":0,\"HIRED\":0,\"REJECTED\":0,\"WITHDRAWN\":0}")));
    }

    private Job job(String title, JobStatus status, boolean deleted) {
        Job job = new Job();
        job.setTitle(title);
        job.setDescription("Java and Spring Boot");
        job.setStatus(status);
        if (deleted) {
            job.setDeletedAt(Instant.now());
        }
        return jobRepository.save(job);
    }

    private void apply(String name, Job job, ApplicationStatus stage) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
        candidate = candidateRepository.save(candidate);
        Application application = new Application(candidate, job);
        application.setStatus(stage);
        applicationRepository.save(application);
    }
}
