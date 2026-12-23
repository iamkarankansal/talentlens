package com.talentlens.candidate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CandidateDuplicateApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    @Test
    void findsACandidateWithTheSameEmailIgnoringCase() throws Exception {
        create("Asha Verma", "asha@example.com", null);
        create("Ravi Kumar", "ravi@example.com", null);

        mockMvc.perform(get("/api/v1/candidates/duplicates").param("email", "  ASHA@Example.com "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fullName", contains("Asha Verma")));
    }

    @Test
    void findsACandidateWithTheSamePhoneDigitsWhateverTheFormatting() throws Exception {
        create("Asha Verma", "asha@example.com", "+91 (98) 765-43210");
        create("Ravi Kumar", "ravi@example.com", "98765 43211");
        create("No Phone", "nophone@example.com", null);

        mockMvc.perform(get("/api/v1/candidates/duplicates").param("phone", "919876543210"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fullName", contains("Asha Verma")));
        mockMvc.perform(get("/api/v1/candidates/duplicates").param("phone", "98.765.43211"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fullName", contains("Ravi Kumar")));
    }

    @Test
    void matchesEitherTheEmailOrThePhoneOldestFirst() throws Exception {
        create("Asha Verma", "asha@example.com", null);
        create("Asha Second", "asha.v@example.com", "+1 555 010 0199");
        create("Unrelated", "other@example.com", "555 010 0200");

        mockMvc.perform(get("/api/v1/candidates/duplicates")
                        .param("email", "asha@example.com").param("phone", "15550100199"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fullName", contains("Asha Verma", "Asha Second")));
    }

    @Test
    void returnsAnEmptyListWhenNothingMatches() throws Exception {
        create("Asha Verma", "asha@example.com", "+91 98765 43210");

        mockMvc.perform(get("/api/v1/candidates/duplicates")
                        .param("email", "new@example.com").param("phone", "9876543210"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void requiresAnEmailOrAPhoneWithDigits() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/duplicates"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("email or phone is required"));
        mockMvc.perform(get("/api/v1/candidates/duplicates").param("email", " ").param("phone", " "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/candidates/duplicates").param("phone", "(--)"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("phone must contain digits"));
    }

    @Test
    void keepsOnlyTheDigitsOfAPhoneNumber() {
        assertThat(CandidateService.phoneDigits("+91 (98) 765-43210")).isEqualTo("919876543210");
        assertThat(CandidateService.phoneDigits("555.010.0199")).isEqualTo("5550100199");
        assertThat(CandidateService.phoneDigits("()-")).isEmpty();
    }

    private void create(String name, String email, String phone) throws Exception {
        String phoneJson = phone == null ? "null" : "\"" + phone + "\"";
        mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"email\":\"" + email + "\",\"phone\":" + phoneJson + "}"))
                .andExpect(status().isCreated());
    }
}
