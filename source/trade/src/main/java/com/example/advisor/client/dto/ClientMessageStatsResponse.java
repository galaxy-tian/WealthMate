package com.example.advisor.client.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ClientMessageStatsResponse {

    private long unread;
    private long risk;
    private long trade;
    private long rebalance;
    private long report;
}
