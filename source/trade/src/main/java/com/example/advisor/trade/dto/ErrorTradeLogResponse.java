package com.example.advisor.trade.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ErrorTradeLogResponse {

    private Long logId;
    private String operationType;
    private String beforeStatus;
    private String afterStatus;
    private Long originalFundId;
    private Long replacementFundId;
    private String operationContent;
    private String operatorName;
    private LocalDateTime createTime;
}
