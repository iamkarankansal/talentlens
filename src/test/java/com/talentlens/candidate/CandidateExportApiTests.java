package com.talentlens.candidate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CandidateExportApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    @Test
    void exportsCandidatesAsCsvInTheRequestedOrder() throws Exception {
        Candidate jane = candidate("Doe, Jane", "jane@example.com", CandidateSource.REFERRAL,
                List.of("Java", "Spring"), List.of("relocating"));
        Candidate amit = candidate("Amit Shah", "amit@example.com", null, List.of(), List.of());

        String body = mockMvc.perform(get("/api/v1/candidates/export").param("sort", "fullName,asc"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("attachment; filename=\"candidates.csv\"")))
                .andExpect(content().string(startsWith(CandidateCsvWriter.HEADER + "\r\n")))
                .andReturn().getResponse().getContentAsString();

        String[] lines = body.split("\r\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[1]).startsWith(amit.getId() + ",Amit Shah,amit@example.com,555-0100,,,,,,");
        assertThat(lines[2]).startsWith(jane.getId() + ",\"Doe, Jane\",jane@example.com,555-0100,REFERRAL,"
                + "Backend Engineer,4.5,Java; Spring,relocating,");
        assertThat(Instant.parse(lines[2].substring(lines[2].lastIndexOf(',') + 1)))
                .isCloseTo(jane.getCreatedAt(), within(1, ChronoUnit.SECONDS));
    }

    @Test
    void honoursTheListFilters() throws Exception {
        candidate("Asha Verma", "asha@example.com", CandidateSource.REFERRAL, List.of("Java"), List.of("remote"));
        candidate("Ravi Kumar", "ravi@example.com", CandidateSource.AGENCY, List.of("Java"), List.of());
        candidate("Meera Iyer", "meera@example.com", CandidateSource.REFERRAL, List.of("Python"), List.of());

        String bySource = export("source", "REFERRAL");
        assertThat(bySource).contains("asha@example.com").contains("meera@example.com")
                .doesNotContain("ravi@example.com");

        String bySkill = export("skill", "java");
        assertThat(bySkill).contains("asha@example.com").contains("ravi@example.com")
                .doesNotContain("meera@example.com");

        String byTag = export("tag", "remote");
        assertThat(byTag.split("\r\n")).hasSize(2);
        assertThat(byTag).contains("asha@example.com");

        String bySearch = export("q", "nobody");
        assertThat(bySearch).isEqualTo(CandidateCsvWriter.HEADER + "\r\n");
    }

    @Test
    void rejectsTheSameBadInputAsTheList() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/export").param("minExperience", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/candidates/export").param("sort", "resumeText"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/candidates/export").param("source", "NEWSPAPER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void neutralisesSpreadsheetFormulasInNames() throws Exception {
        candidate("=HYPERLINK(\"x\")", "evil@example.com", null, List.of(), List.of());

        assertThat(export("q", "evil")).contains(",\"'=HYPERLINK(\"\"x\"\")\",");
    }

    private String export(String param, String value) throws Exception {
        return mockMvc.perform(get("/api/v1/candidates/export").param(param, value))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private Candidate candidate(String name, String email, CandidateSource source, List<String> skills,
                                List<String> tags) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(email);
        candidate.setPhone("555-0100");
        candidate.setSource(source);
        if (!skills.isEmpty()) {
            candidate.setProfile("Backend Engineer", 4.5, skills, Instant.now());
        }
        candidate.getTags().addAll(tags);
        return repository.save(candidate);
    }
}
