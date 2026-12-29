package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FundPoolResponse {

    private Long poolId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private String poolStatus;
    private String inReason;
    private String outReason;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
