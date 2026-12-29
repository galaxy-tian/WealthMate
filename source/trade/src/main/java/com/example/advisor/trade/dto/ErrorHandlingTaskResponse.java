package com.example.advisor.trade.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ErrorHandlingTaskResponse {

    private Long errorTaskId;
    private String errorTaskNo;
    private Long deliveryOrderId;
    private Long originalOrderId;
    private Long originalOrderItemId;
    private Long wealthAccountId;
    private String accountNo;
    private Long originalFundId;
    private String originalFundCode;
    private String originalFundName;
    private Long replacementFundId;
    private String replacementFundCode;
    private String replacementFundName;
    private String status;
    private String errorReason;
    private LocalDateTime createdAt;
}
