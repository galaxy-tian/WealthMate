package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ErrorTradeQueryRequest {

    private String keyword;
    private String errorType;
    private String handleStatus;
    private Long productId;
    private Long accountId;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean includeTestData;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;

    public String getStatus() {
        return handleStatus;
    }

    public void setStatus(String status) {
        this.handleStatus = status;
    }
}
