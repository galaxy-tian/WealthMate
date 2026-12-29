package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class WealthAccountQueryRequest {

    private String keyword;
    private Long customerId;
    private Long productId;
    private String accountNo;
    private String riskLevel;
    private String deviationStatus;
    private String status;
    private boolean includeTestData;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
