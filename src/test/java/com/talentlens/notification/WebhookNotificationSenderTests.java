package com.talentlens.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.talentlens.application.ApplicationRepository;
import com.talentlens.application.ApplicationStatus;
import com.talentlens.application.ApplicationStatusChangeRepository;
import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.Job;
import com.talentlens.job.JobRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class WebhookNotificationSenderTests {

    private static final BlockingQueue<Received> RECEIVED = new LinkedBlockingQueue<>();
    private static volatile int responseStatus = 204;
    private static final HttpServer SERVER = startServer();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WebhookNotificationSender webhookSender;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private ApplicationStatusChangeRepository statusChangeRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private JobRepository jobRepository;

    @DynamicPropertySource
    static void webhookUrl(DynamicPropertyRegistry registry) {
        registry.add("talentlens.notifications.webhook.url",
                () -> "http://localhost:" + SERVER.getAddress().getPort() + "/hooks/talentlens");
        registry.add("talentlens.notifications.webhook.timeout", () -> "2s");
    }

    @AfterAll
    static void stopServer() {
        SERVER.stop(0);
    }

    @BeforeEach
    void clean() {
        RECEIVED.clear();
        responseStatus = 204;
        statusChangeRepository.deleteAll();
        applicationRepository.deleteAll();
        candidateRepository.deleteAll();
        jobRepository.deleteAll();
    }

    @Test
    void postsStageChangesAsJson() throws Exception {
        Candidate candidate = new Candidate();
        candidate.setFullName("Asha Verma");
        candidate.setEmail("asha.verma@example.com");
        Long candidateId = candidateRepository.save(candidate).getId();
        Job job = new Job();
        job.setTitle("Backend Engineer");
        job.setDescription("Java and Spring Boot");
        Long jobId = jobRepository.save(job).getId();
        String created = mockMvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + ",\"jobId\":" + jobId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long applicationId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().isOk());

        Received received = RECEIVED.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.method()).isEqualTo("POST");
        assertThat(received.path()).isEqualTo("/hooks/talentlens");
        assertThat(received.contentType()).startsWith("application/json");
        assertThat(received.eventHeader()).isEqualTo("application.stage_changed");
        JsonNode json = objectMapper.readTree(received.body());
        assertThat(json.get("event").asText()).isEqualTo("application.stage_changed");
        assertThat(json.get("applicationId").asLong()).isEqualTo(applicationId);
        assertThat(json.get("candidateId").asLong()).isEqualTo(candidateId);
        assertThat(json.get("candidateName").asText()).isEqualTo("Asha Verma");
        assertThat(json.get("jobId").asLong()).isEqualTo(jobId);
        assertThat(json.get("jobTitle").asText()).isEqualTo("Backend Engineer");
        assertThat(json.get("fromStage").asText()).isEqualTo("APPLIED");
        assertThat(json.get("toStage").asText()).isEqualTo("SCREENING");
        assertThat(json.get("changedAt").asText()).isNotBlank();
        assertThat(json.get("subject").asText()).isEqualTo("Your application for Backend Engineer");
        assertThat(json.get("body").asText()).contains("from applied to screening");
    }

    @Test
    void aRejectingWebhookDoesNotUndoTheChange() throws Exception {
        responseStatus = 500;
        Candidate candidate = new Candidate();
        candidate.setFullName("Ravi Kumar");
        candidate.setEmail("ravi.kumar@example.com");
        Long candidateId = candidateRepository.save(candidate).getId();
        Job job = new Job();
        job.setTitle("Data Engineer");
        job.setDescription("Python and SQL");
        Long jobId = jobRepository.save(job).getId();
        String created = mockMvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + ",\"jobId\":" + jobId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long applicationId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("REJECTED")));

        assertThat(RECEIVED.poll(5, TimeUnit.SECONDS)).isNotNull();
    }

    @Test
    void responsesOutside2xxAreErrors() {
        responseStatus = 503;
        StageChangeEvent event = new StageChangeEvent(1L, 2L, "Ravi Kumar", "ravi@example.com", 3L,
                "Backend Engineer", ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW, Instant.now());

        assertThatThrownBy(() -> webhookSender.stageChanged(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("503");
    }

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String body;
                try (InputStream in = exchange.getRequestBody()) {
                    body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                RECEIVED.add(new Received(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst("Content-Type"),
                        exchange.getRequestHeaders().getFirst("X-TalentLens-Event"), body));
                exchange.sendResponseHeaders(responseStatus, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Received(String method, String path, String contentType, String eventHeader, String body) {
    }
}
