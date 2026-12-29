package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
public class PositionChangeLogQueryRequest {

    private String wealthAccountIdText;
    private String fundIdText;
    private String tradeOrderIdText;
    private String deliveryOrderIdText;

    private Long wealthAccountId;
    private Long fundId;
    private String sourceType;
    private Long tradeOrderId;
    private Long deliveryOrderId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime createdFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime createdTo;
    private boolean includeTestData;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
