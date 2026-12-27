package com.talentlens.interview;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Interviews", description = "Interviews scheduled for applications")
public class InterviewController {

    private final InterviewService service;

    public InterviewController(InterviewService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/applications/{id}/interviews")
    public ResponseEntity<InterviewResponse> schedule(@PathVariable Long id,
            @Valid @RequestBody InterviewRequest request) {
        InterviewResponse created = service.schedule(id, request);
        return ResponseEntity.created(URI.create("/api/v1/applications/" + id + "/interviews")).body(created);
    }

    @GetMapping("/api/v1/applications/{id}/interviews")
    public List<InterviewResponse> list(@PathVariable Long id) {
        return service.listForApplication(id);
    }

    @GetMapping("/api/v1/interviews")
    public List<InterviewResponse> upcoming(@RequestParam(required = false) String interviewer,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        return service.upcoming(interviewer, from, to);
    }

    @PostMapping("/api/v1/interviews/{id}/reschedule")
    public InterviewResponse reschedule(@PathVariable Long id,
            @Valid @RequestBody InterviewRescheduleRequest request) {
        return service.reschedule(id, request);
    }

    @PostMapping("/api/v1/interviews/{id}/cancel")
    public InterviewResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @PutMapping("/api/v1/interviews/{id}/feedback")
    public InterviewResponse recordFeedback(@PathVariable Long id,
            @Valid @RequestBody InterviewFeedbackRequest request) {
        return service.recordFeedback(id, request);
    }
}
