package com.talentlens.application;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationTrendApiTests {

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clean() {
        statusChangeRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void countsTheJobsApplicationsPerDayOverTheLastThirtyDaysByDefault() throws Exception {
        Job job = job("Backend Engineer");
        apply("Asha Verma", job, 0);
        apply("Ravi Kumar", job, 0);
        apply("Meera Iyer", job, 3);
        apply("Neha Singh", job, 40);
        apply("Arjun Rao", job("Data Engineer"), 0);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/application-trend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId", is(job.getId().intValue())))
                .andExpect(jsonPath("$.jobTitle", is("Backend Engineer")))
                .andExpect(jsonPath("$.days", is(30)))
                .andExpect(jsonPath("$.total", is(3)))
                .andExpect(jsonPath("$.daily", hasSize(30)))
                .andExpect(jsonPath("$.daily[0].date", is(today.minusDays(29).toString())))
                .andExpect(jsonPath("$.daily[26].date", is(today.minusDays(3).toString())))
                .andExpect(jsonPath("$.daily[26].applications", is(1)))
                .andExpect(jsonPath("$.daily[28].applications", is(0)))
                .andExpect(jsonPath("$.daily[29].date", is(today.toString())))
                .andExpect(jsonPath("$.daily[29].applications", is(2)));
    }

    @Test
    void widensTheWindowWithTheDaysParameter() throws Exception {
        Job job = job("Backend Engineer");
        apply("Asha Verma", job, 0);
        apply("Neha Singh", job, 40);

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/application-trend").param("days", "60"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days", is(60)))
                .andExpect(jsonPath("$.total", is(2)))
                .andExpect(jsonPath("$.daily", hasSize(60)))
                .andExpect(jsonPath("$.daily[19].applications", is(1)));
    }

    @Test
    void rejectsADayCountOutsideTheAllowedRange() throws Exception {
        Job job = job("Backend Engineer");

        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/application-trend").param("days", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/jobs/" + job.getId() + "/application-trend").param("days", "366"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundForAnUnknownJob() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/999999/application-trend")).andExpect(status().isNotFound());
    }

    private Job job(String title) {
        Job job = new Job();
        job.setTitle(title);
        job.setDescription("Java and Spring Boot");
        return jobRepository.save(job);
    }

    private void apply(String name, Job job, int daysAgo) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
        candidate = candidateRepository.save(candidate);
        Long id = applicationRepository.save(new Application(candidate, job)).getId();
        if (daysAgo > 0) {
            Instant createdAt = Instant.now().minus(Duration.ofDays(daysAgo));
            jdbcTemplate.update("update applications set created_at = ? where id = ?", Timestamp.from(createdAt), id);
        }
    }
}
