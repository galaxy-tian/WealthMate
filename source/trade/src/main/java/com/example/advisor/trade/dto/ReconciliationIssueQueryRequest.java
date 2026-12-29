package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
public class ReconciliationIssueQueryRequest {

    private String wealthAccountIdText;
    private String sourceTradeOrderIdText;
    private String sourceDeliveryOrderIdText;

    private String issueCode;
    private String issueType;
    private String riskLevel;
    private String status;
    private Long wealthAccountId;
    private Long sourceTradeOrderId;
    private Long sourceDeliveryOrderId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime discoveredFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime discoveredTo;
    private boolean includeTestData;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
