package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class TradeOrderQueryRequest {

    private String orderIdText;
    private String businessKey;

    private Long taskId;
    private Long productId;
    private Long wealthAccountId;
    private String customer;
    private String product;
    private String settlementStatus;
    private String status;
    private String orderType;
    private String orderNo;
    private String tradeOrderNo;
    private String direction;
    private boolean includeTestData;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
