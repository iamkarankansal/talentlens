package com.talentlens.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentlens.application.ApplicationRepository;
import com.talentlens.application.ApplicationStatus;
import com.talentlens.application.ApplicationStatusChangeRepository;
import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class StageChangeNotificationApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private ApplicationStatusChangeRepository statusChangeRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private JobRepository jobRepository;

    @MockitoBean
    private NotificationSender sender;

    private Long candidateId;
    private Long jobId;

    @BeforeEach
    void clean() {
        statusChangeRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void notifiesTheSenderAfterAStageChange() throws Exception {
        Long id = apply();
        verify(sender, never()).stageChanged(any());

        mockMvc.perform(changeStatus(id, "SCREENING")).andExpect(status().isOk());

        ArgumentCaptor<StageChangeEvent> captor = ArgumentCaptor.forClass(StageChangeEvent.class);
        verify(sender).stageChanged(captor.capture());
        StageChangeEvent event = captor.getValue();
        assertThat(event.applicationId()).isEqualTo(id);
        assertThat(event.candidateId()).isEqualTo(candidateId);
        assertThat(event.candidateName()).isEqualTo("Asha Verma");
        assertThat(event.candidateEmail()).isEqualTo("asha.verma@example.com");
        assertThat(event.jobId()).isEqualTo(jobId);
        assertThat(event.jobTitle()).isEqualTo("Backend Engineer");
        assertThat(event.fromStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(event.toStatus()).isEqualTo(ApplicationStatus.SCREENING);
        assertThat(event.changedAt()).isNotNull();
    }

    @Test
    void refusedStageChangesNotifyNobody() throws Exception {
        Long id = apply();

        mockMvc.perform(changeStatus(id, "OFFER")).andExpect(status().isConflict());

        verify(sender, never()).stageChanged(any());
    }

    @Test
    void aFailingSenderDoesNotUndoTheChange() throws Exception {
        Long id = apply();
        doThrow(new IllegalStateException("webhook down")).when(sender).stageChanged(any());

        mockMvc.perform(changeStatus(id, "REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("REJECTED")));

        mockMvc.perform(get("/api/v1/applications/" + id + "/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].toStatus", contains("APPLIED", "REJECTED")));
    }

    private Long apply() throws Exception {
        Candidate candidate = new Candidate();
        candidate.setFullName("Asha Verma");
        candidate.setEmail("asha.verma@example.com");
        candidateId = candidateRepository.save(candidate).getId();

        Job job = new Job();
        job.setTitle("Backend Engineer");
        job.setDescription("Java and Spring Boot");
        jobId = jobRepository.save(job).getId();

        String body = mockMvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + ",\"jobId\":" + jobId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private RequestBuilder changeStatus(Long id, String status) {
        return put("/api/v1/applications/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}");
    }
}
