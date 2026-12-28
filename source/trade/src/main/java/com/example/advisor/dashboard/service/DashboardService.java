package com.example.advisor.dashboard.service;

import com.example.advisor.dashboard.dto.DashboardChartsResponse;
import com.example.advisor.dashboard.dto.DashboardSummaryResponse;

public interface DashboardService {

    DashboardSummaryResponse getSummary();

    DashboardChartsResponse getCharts();
}
