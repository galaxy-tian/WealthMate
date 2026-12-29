package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioProductRuleRequest {

    @DecimalMin(value = "0", message = "minBuyAmount must be greater than or equal to 0")
    private BigDecimal minBuyAmount;

    @DecimalMin(value = "0", message = "minAppendAmount must be greater than or equal to 0")
    private BigDecimal minAppendAmount;

    @DecimalMin(value = "0", message = "minRedeemAmount must be greater than or equal to 0")
    private BigDecimal minRedeemAmount;

    @Min(value = 0, message = "lockPeriodDays must be greater than or equal to 0")
    private Integer lockPeriodDays;

    private String feeRule;
    private String redeemRule;

    @Size(max = 32, message = "status length must be less than or equal to 32")
    private String status;
}
