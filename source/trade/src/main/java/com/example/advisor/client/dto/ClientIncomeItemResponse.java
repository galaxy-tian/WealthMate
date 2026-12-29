package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ClientIncomeItemResponse {

    private Long incomeId;
    private Long productId;
    private Long fundId;
    private String productName;
    private LocalDate incomeDate;
    private String incomeType;
    private String incomeTypeLabel;
    private BigDecimal incomeAmount = BigDecimal.ZERO;
    private BigDecimal accumulatedIncome = BigDecimal.ZERO;
    private BigDecimal incomeRate = BigDecimal.ZERO;
}
