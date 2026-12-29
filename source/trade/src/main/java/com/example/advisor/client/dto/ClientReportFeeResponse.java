package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientReportFeeResponse {

    private String feeType;
    private String feeTypeLabel;
    private BigDecimal feeAmount;
}
