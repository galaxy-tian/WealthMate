package com.example.advisor.client.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ClientReportStatsResponse {

    private long total;
    private long currentYear;
    private long monthly;
    private long quarterly;
}
