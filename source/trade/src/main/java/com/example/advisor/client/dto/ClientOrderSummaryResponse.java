package com.example.advisor.client.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ClientOrderSummaryResponse {

    private long total;
    private long processing;
    private long confirmed;
    private long abnormal;
}
