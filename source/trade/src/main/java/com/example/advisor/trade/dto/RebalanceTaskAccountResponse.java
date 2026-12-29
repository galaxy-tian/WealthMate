package com.example.advisor.trade.dto;

import lombok.Data;

import java.util.List;
import java.math.BigDecimal;

@Data
public class RebalanceTaskAccountResponse {

    private Long taskAccountId;
    private Long wealthAccountId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private String status;
    private String exclusionReason;
    private List<String> heldFunds;
    private BigDecimal allocatable;
    private BigDecimal estimatedFee;
    public record Trade(String fund, BigDecimal current, BigDecimal target, String side, BigDecimal amount, BigDecimal fee) {}
    private List<Trade> plannedTrades;
}
