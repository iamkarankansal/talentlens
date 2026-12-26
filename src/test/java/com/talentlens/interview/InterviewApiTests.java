package com.talentlens.interview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class InterviewApiTests {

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
    void schedulesInterviewsAndListsThemEarliestFirst() throws Exception {
        Long id = apply();
        Instant later = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        Instant sooner = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);

        mockMvc.perform(schedule(id, interview(later, 60, "  Priya Nair  ", "VIDEO")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.applicationId", is(id.intValue())))
                .andExpect(jsonPath("$.startsAt", is(later.toString())))
                .andExpect(jsonPath("$.endsAt", is(later.plus(60, ChronoUnit.MINUTES).toString())))
                .andExpect(jsonPath("$.durationMinutes", is(60)))
                .andExpect(jsonPath("$.interviewer", is("Priya Nair")))
                .andExpect(jsonPath("$.mode", is("VIDEO")))
                .andExpect(jsonPath("$.status", is("SCHEDULED")))
                .andExpect(jsonPath("$.createdAt", notNullValue()));
        mockMvc.perform(schedule(id, interview(sooner, 30, "Rahul Mehta", "PHONE")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/applications/" + id + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].interviewer", contains("Rahul Mehta", "Priya Nair")))
                .andExpect(jsonPath("$[*].mode", contains("PHONE", "VIDEO")));
    }

    @Test
    void rejectsInvalidInterviews() throws Exception {
        Long id = apply();
        Instant future = Instant.now().plus(2, ChronoUnit.DAYS);

        mockMvc.perform(schedule(id, interview(Instant.now().minus(1, ChronoUnit.HOURS), 60, "Priya", "VIDEO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.startsAt", is("startsAt must be in the future")));
        mockMvc.perform(schedule(id, interview(future, 5, "Priya", "VIDEO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.durationMinutes", is("durationMinutes must be between 15 and 480")));
        mockMvc.perform(schedule(id, interview(future, 60, " ", "VIDEO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.interviewer", is("interviewer is required")));
        mockMvc.perform(schedule(id, "{\"startsAt\":\"" + future + "\",\"durationMinutes\":60,\"interviewer\":\"Priya\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.mode", is("mode is required")));
        mockMvc.perform(schedule(id, interview(future, 60, "Priya", "CARRIER_PIGEON")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/applications/" + id + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void refusesAnInterviewThatOverlapsTheSameInterviewersSchedule() throws Exception {
        Long first = apply("asha.verma@example.com");
        Long second = apply("vikram.rao@example.com");
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        mockMvc.perform(schedule(first, interview(start, 60, "Priya Nair", "VIDEO")))
                .andExpect(status().isCreated());

        mockMvc.perform(schedule(second, interview(start.plus(30, ChronoUnit.MINUTES), 60, "priya nair", "PHONE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("priya nair already has interview")));
        mockMvc.perform(schedule(second, interview(start.minus(30, ChronoUnit.MINUTES), 45, " Priya Nair ", "ONSITE")))
                .andExpect(status().isConflict());
        mockMvc.perform(schedule(first, interview(start.minus(4, ChronoUnit.HOURS), 480, "Priya Nair", "ONSITE")))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/applications/" + second + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void allowsBackToBackInterviewsAndOtherInterviewersAtTheSameTime() throws Exception {
        Long first = apply("asha.verma@example.com");
        Long second = apply("vikram.rao@example.com");
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        mockMvc.perform(schedule(first, interview(start, 60, "Priya Nair", "VIDEO")))
                .andExpect(status().isCreated());

        mockMvc.perform(schedule(second, interview(start.plus(60, ChronoUnit.MINUTES), 30, "Priya Nair", "VIDEO")))
                .andExpect(status().isCreated());
        mockMvc.perform(schedule(second, interview(start.minus(30, ChronoUnit.MINUTES), 30, "Priya Nair", "PHONE")))
                .andExpect(status().isCreated());
        mockMvc.perform(schedule(second, interview(start, 60, "Rahul Mehta", "ONSITE")))
                .andExpect(status().isCreated());

        assertThat(interviewRepository.count()).isEqualTo(4);
    }

    @Test
    void refusesInterviewsForClosedApplications() throws Exception {
        Long id = apply();
        mockMvc.perform(put("/api/v1/applications/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(schedule(id, interview(Instant.now().plus(1, ChronoUnit.DAYS), 45, "Priya", "ONSITE")))
                .andExpect(status().isConflict());
    }

    @Test
    void deletingTheApplicationDeletesItsInterviews() throws Exception {
        Long id = apply();
        mockMvc.perform(schedule(id, interview(Instant.now().plus(1, ChronoUnit.DAYS), 45, "Priya", "ONSITE")))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/applications/" + id)).andExpect(status().isNoContent());

        assertThat(interviewRepository.findByApplicationIdOrderByStartsAtAscIdAsc(id)).isEmpty();
        mockMvc.perform(get("/api/v1/applications/" + id + "/interviews")).andExpect(status().isNotFound());
    }

    @Test
    void returnsNotFoundForAnUnknownApplication() throws Exception {
        mockMvc.perform(schedule(999999L, interview(Instant.now().plus(1, ChronoUnit.DAYS), 60, "Priya", "VIDEO")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/applications/999999/interviews")).andExpect(status().isNotFound());
    }

    @Test
    void reschedulesAnInterviewAndFreesItsOldSlot() throws Exception {
        Long first = apply("asha.verma@example.com");
        Long second = apply("vikram.rao@example.com");
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Long interviewId = scheduledId(first, interview(start, 60, "Priya Nair", "VIDEO"));

        Instant moved = start.plus(30, ChronoUnit.MINUTES);
        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + moved + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(interviewId.intValue())))
                .andExpect(jsonPath("$.startsAt", is(moved.toString())))
                .andExpect(jsonPath("$.durationMinutes", is(60)))
                .andExpect(jsonPath("$.endsAt", is(moved.plus(60, ChronoUnit.MINUTES).toString())))
                .andExpect(jsonPath("$.status", is("SCHEDULED")));

        Instant later = start.plus(1, ChronoUnit.DAYS);
        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + later + "\",\"durationMinutes\":90}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durationMinutes", is(90)))
                .andExpect(jsonPath("$.endsAt", is(later.plus(90, ChronoUnit.MINUTES).toString())));

        mockMvc.perform(schedule(second, interview(start, 60, "Priya Nair", "PHONE")))
                .andExpect(status().isCreated());
        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + start.plus(15, ChronoUnit.MINUTES) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Priya Nair already has interview")));

        mockMvc.perform(get("/api/v1/applications/" + first + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].startsAt", is(later.toString())));
    }

    @Test
    void cancelledInterviewsStayListedAndFreeTheInterviewer() throws Exception {
        Long first = apply("asha.verma@example.com");
        Long second = apply("vikram.rao@example.com");
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Long interviewId = scheduledId(first, interview(start, 60, "Priya Nair", "VIDEO"));

        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")));

        mockMvc.perform(get("/api/v1/applications/" + first + "/interviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status", is("CANCELLED")));
        mockMvc.perform(schedule(second, interview(start, 60, "Priya Nair", "PHONE")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/cancel"))
                .andExpect(status().isConflict());
        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + start.plus(1, ChronoUnit.DAYS) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("CANCELLED")));
    }

    @Test
    void refusesInvalidReschedulesAndUnknownInterviews() throws Exception {
        Long id = apply();
        Long interviewId = scheduledId(id, interview(Instant.now().plus(1, ChronoUnit.DAYS), 60, "Priya", "VIDEO"));

        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + Instant.now().minus(1, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.startsAt", is("startsAt must be in the future")));
        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + Instant.now().plus(2, ChronoUnit.DAYS)
                        + "\",\"durationMinutes\":600}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.durationMinutes", is("durationMinutes must be between 15 and 480")));
        mockMvc.perform(reschedule(interviewId, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.startsAt", is("startsAt is required")));

        mockMvc.perform(put("/api/v1/applications/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WITHDRAWN\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(reschedule(interviewId, "{\"startsAt\":\"" + Instant.now().plus(2, ChronoUnit.DAYS) + "\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/cancel"))
                .andExpect(status().isOk());

        mockMvc.perform(reschedule(999999L, "{\"startsAt\":\"" + Instant.now().plus(2, ChronoUnit.DAYS) + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/interviews/999999/cancel"))
                .andExpect(status().isNotFound());
    }

    private Long scheduledId(Long applicationId, String json) throws Exception {
        String body = mockMvc.perform(schedule(applicationId, json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private RequestBuilder reschedule(Long interviewId, String json) {
        return post("/api/v1/interviews/" + interviewId + "/reschedule").contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    private Long apply() throws Exception {
        return apply("asha.verma@example.com");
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

    private static String interview(Instant startsAt, int durationMinutes, String interviewer, String mode) {
        return "{\"startsAt\":\"" + startsAt + "\",\"durationMinutes\":" + durationMinutes
                + ",\"interviewer\":\"" + interviewer + "\",\"mode\":\"" + mode + "\"}";
    }

    private RequestBuilder schedule(Long id, String json) {
        return post("/api/v1/applications/" + id + "/interviews").contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
