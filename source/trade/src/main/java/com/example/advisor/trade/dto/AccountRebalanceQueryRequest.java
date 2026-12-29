package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class AccountRebalanceQueryRequest {

    private Long accountId;
    private String accountNo;
    private Long productId;
    private String rebalanceNo;
    private String status;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
