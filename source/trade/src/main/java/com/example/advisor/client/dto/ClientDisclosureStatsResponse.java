package com.example.advisor.client.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ClientDisclosureStatsResponse {

    private long total;
    private long unread;
    private long riskNotice;
    private long investmentReport;
    private long rebalanceNotice;
}
