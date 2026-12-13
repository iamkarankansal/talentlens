package com.talentlens.dashboard;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Dashboard", description = "Recruiter overview of jobs, candidates and the hiring pipeline")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/dashboard")
    public DashboardResponse summary() {
        return service.summary();
    }
}
