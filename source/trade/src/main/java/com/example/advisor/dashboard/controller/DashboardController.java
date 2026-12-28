package com.example.advisor.dashboard.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.dashboard.dto.DashboardChartsResponse;
import com.example.advisor.dashboard.dto.DashboardSummaryResponse;
import com.example.advisor.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ApiResponse<DashboardSummaryResponse> getSummary() {
        return ApiResponse.ok(dashboardService.getSummary());
    }

    @GetMapping("/charts")
    public ApiResponse<DashboardChartsResponse> getCharts() {
        return ApiResponse.ok(dashboardService.getCharts());
    }
}
