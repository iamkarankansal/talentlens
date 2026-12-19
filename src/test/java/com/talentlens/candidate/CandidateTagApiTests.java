package com.talentlens.candidate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class CandidateTagApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    @Test
    void addsNormalizedTagsOnceAndListsThem() throws Exception {
        Long id = save("asha@example.com");

        addTag(id, "  Strong Communicator ").andExpect(status().isOk())
                .andExpect(jsonPath("$", contains("strong communicator")));
        addTag(id, "Relocating").andExpect(status().isOk());
        addTag(id, "relocating").andExpect(status().isOk())
                .andExpect(jsonPath("$", contains("strong communicator", "relocating")));

        mockMvc.perform(get("/api/v1/candidates/" + id + "/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", contains("strong communicator", "relocating")));
        mockMvc.perform(get("/api/v1/candidates/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", contains("strong communicator", "relocating")));
    }

    @Test
    void removesTagsIgnoringCase() throws Exception {
        Long id = save("asha@example.com");
        addTag(id, "relocating");
        addTag(id, "senior");

        mockMvc.perform(delete("/api/v1/candidates/" + id + "/tags/Relocating"))
                .andExpect(status().isNoContent());
        // Removing a tag the candidate does not have changes nothing.
        mockMvc.perform(delete("/api/v1/candidates/" + id + "/tags/unknown"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/candidates/" + id + "/tags"))
                .andExpect(jsonPath("$", contains("senior")));
    }

    @Test
    void rejectsBlankAndOverlongTags() throws Exception {
        Long id = save("asha@example.com");

        addTag(id, "   ").andExpect(status().isBadRequest());
        addTag(id, "x".repeat(51)).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/candidates/" + id + "/tags"))
                .andExpect(jsonPath("$", empty()));
    }

    @Test
    void limitsTheNumberOfTags() throws Exception {
        Long id = save("asha@example.com");
        for (int i = 0; i < 20; i++) {
            addTag(id, "tag-" + i).andExpect(status().isOk());
        }

        addTag(id, "one-too-many").andExpect(status().isBadRequest());
        // An existing tag is still accepted, since it adds nothing.
        addTag(id, "tag-0").andExpect(status().isOk());
    }

    @Test
    void filtersTheCandidateListByEveryGivenTag() throws Exception {
        Long asha = save("asha@example.com");
        Long ravi = save("ravi@example.com");
        save("meera@example.com");
        addTag(asha, "relocating");
        addTag(asha, "senior");
        addTag(ravi, "relocating");

        mockMvc.perform(get("/api/v1/candidates").param("tag", " Relocating "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].email",
                        containsInAnyOrder("asha@example.com", "ravi@example.com")));

        mockMvc.perform(get("/api/v1/candidates").param("tag", "relocating").param("tag", "SENIOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("asha@example.com"));

        mockMvc.perform(get("/api/v1/candidates").param("tag", "unknown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // A blank tag is ignored rather than matching nothing.
        mockMvc.perform(get("/api/v1/candidates").param("tag", " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void combinesTheTagFilterWithSearch() throws Exception {
        Long asha = save("asha@example.com");
        Long ravi = save("ravi@example.com");
        addTag(asha, "relocating");
        addTag(ravi, "relocating");

        mockMvc.perform(get("/api/v1/candidates").param("tag", "relocating").param("q", "ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("ravi@example.com"));
    }

    @Test
    void returnsNotFoundForUnknownCandidate() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/9999/tags")).andExpect(status().isNotFound());
        addTag(9999L, "senior").andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/candidates/9999/tags/senior")).andExpect(status().isNotFound());
    }

    @Test
    void deletesATaggedCandidate() throws Exception {
        Long id = save("asha@example.com");
        addTag(id, "senior");

        mockMvc.perform(delete("/api/v1/candidates/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/candidates/" + id)).andExpect(status().isNotFound());
    }

    private ResultActions addTag(Long id, String tag) throws Exception {
        return mockMvc.perform(post("/api/v1/candidates/" + id + "/tags").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tag\":\"" + tag + "\"}"));
    }

    private Long save(String email) {
        Candidate candidate = new Candidate();
        candidate.setFullName("Asha Verma");
        candidate.setEmail(email);
        return repository.save(candidate).getId();
    }
}
