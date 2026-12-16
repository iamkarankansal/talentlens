package com.talentlens.application;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class StaleApplicationsApiTests {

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

    private Job backend;

    @BeforeEach
    void setUp() {
        statusChangeRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();

        backend = job("Backend Engineer", false);

        Long waiting = apply("Asha Verma", backend, ApplicationStatus.APPLIED);
        move(waiting, null, ApplicationStatus.APPLIED, 20);

        Long screening = apply("Ravi Kumar", backend, ApplicationStatus.SCREENING);
        move(screening, null, ApplicationStatus.APPLIED, 40);
        move(screening, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, 30);

        Long recent = apply("Meera Iyer", backend, ApplicationStatus.SCREENING);
        move(recent, null, ApplicationStatus.APPLIED, 50);
        move(recent, ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, 2);

        Long rejected = apply("Neha Singh", backend, ApplicationStatus.REJECTED);
        move(rejected, null, ApplicationStatus.APPLIED, 60);
        move(rejected, ApplicationStatus.APPLIED, ApplicationStatus.REJECTED, 55);

        Long onDeletedJob = apply("Kiran Rao", job("Data Engineer", true), ApplicationStatus.APPLIED);
        move(onDeletedJob, null, ApplicationStatus.APPLIED, 90);
    }

    @Test
    void listsOpenApplicationsWithoutARecentStageChangeOldestFirst() throws Exception {
        mockMvc.perform(get("/api/v1/applications/stale"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].candidateName", is("Ravi Kumar")))
                .andExpect(jsonPath("$[0].jobId", is(backend.getId().intValue())))
                .andExpect(jsonPath("$[0].jobTitle", is("Backend Engineer")))
                .andExpect(jsonPath("$[0].status", is("SCREENING")))
                .andExpect(jsonPath("$[0].daysInStage", is(30)))
                .andExpect(jsonPath("$[1].candidateName", is("Asha Verma")))
                .andExpect(jsonPath("$[1].status", is("APPLIED")))
                .andExpect(jsonPath("$[1].daysInStage", is(20)));
    }

    @Test
    void honoursTheDaysParameter() throws Exception {
        mockMvc.perform(get("/api/v1/applications/stale").param("days", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].candidateName", is("Ravi Kumar")));

        mockMvc.perform(get("/api/v1/applications/stale").param("days", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void rejectsDaysOutOfRange() throws Exception {
        mockMvc.perform(get("/api/v1/applications/stale").param("days", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/applications/stale").param("days", "366"))
                .andExpect(status().isBadRequest());
    }

    private Job job(String title, boolean deleted) {
        Job job = new Job();
        job.setTitle(title);
        job.setDescription("Java and Spring Boot");
        if (deleted) {
            job.setDeletedAt(Instant.now());
        }
        return jobRepository.save(job);
    }

    private Long apply(String name, Job job, ApplicationStatus status) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
        candidate = candidateRepository.save(candidate);
        Application application = new Application(candidate, job);
        application.setStatus(status);
        return applicationRepository.save(application).getId();
    }

    private void move(Long applicationId, ApplicationStatus from, ApplicationStatus to, long daysAgo) {
        statusChangeRepository.save(new ApplicationStatusChange(applicationId, from, to,
                Instant.now().minus(Duration.ofDays(daysAgo)).minus(Duration.ofMinutes(5))));
    }
}
