package com.maintainflow.dashboard;

import java.time.LocalDateTime;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.maintainflow.dashboard.dto.DashboardResponse;

/** GET /api/dashboard: the shared dashboard for every role (UC-14, FR-30, FR-31). */
@RestController
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/api/dashboard")
    public DashboardResponse dashboard() {
        return dashboardService.build(LocalDateTime.now());
    }
}
