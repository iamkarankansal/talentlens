package com.talentlens.candidate;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class CandidateSourceApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CandidateRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    @Test
    void recordsTheSourceOnCreateAndReturnsIt() throws Exception {
        Long id = create("asha@example.com", "\"REFERRAL\"");

        mockMvc.perform(get("/api/v1/candidates/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("REFERRAL"));
    }

    @Test
    void leavesTheSourceEmptyWhenNotGiven() throws Exception {
        Long id = create("asha@example.com", null);

        mockMvc.perform(get("/api/v1/candidates/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source", nullValue()));
    }

    @Test
    void updatesAndClearsTheSource() throws Exception {
        Long id = create("asha@example.com", "\"JOB_BOARD\"");

        mockMvc.perform(put("/api/v1/candidates/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(body("asha@example.com", "\"AGENCY\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("AGENCY"));

        mockMvc.perform(put("/api/v1/candidates/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(body("asha@example.com", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source", nullValue()));
    }

    @Test
    void rejectsAnUnknownSource() throws Exception {
        submit("asha@example.com", "\"NEWSPAPER\"").andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/candidates").param("source", "NEWSPAPER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter source"));
    }

    @Test
    void filtersTheCandidateListBySource() throws Exception {
        create("asha@example.com", "\"REFERRAL\"");
        create("ravi@example.com", "\"REFERRAL\"");
        create("meera@example.com", "\"CAREERS_SITE\"");
        create("dev@example.com", null);

        mockMvc.perform(get("/api/v1/candidates").param("source", "REFERRAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].email",
                        containsInAnyOrder("asha@example.com", "ravi@example.com")));

        mockMvc.perform(get("/api/v1/candidates").param("source", "REFERRAL").param("q", "ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("ravi@example.com"));

        mockMvc.perform(get("/api/v1/candidates").param("source", "OTHER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/candidates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    private Long create(String email, String source) throws Exception {
        String response = submit(email, source)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.get("id").asLong();
    }

    private ResultActions submit(String email, String source) throws Exception {
        return mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON)
                .content(body(email, source)));
    }

    private static String body(String email, String source) {
        String sourceField = source == null ? "" : ",\"source\":" + source;
        return "{\"fullName\":\"Asha Verma\",\"email\":\"" + email + "\"" + sourceField + "}";
    }
}
