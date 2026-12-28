package com.example.advisor.trade.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AccountRebalanceCreateRequest {

    @NotNull(message = "accountId cannot be null")
    private Long accountId;

    @NotNull(message = "productId cannot be null")
    private Long productId;

    private String rebalanceReason;
    private String creatorName;
    // Optional reductions. Units are yuan for BUY and fund units for SELL.
    public record Limit(Long fundId, String direction, BigDecimal quantity) {}
    private List<Limit> limits;

    // Optional for older clients. The server still derives the plan from locked account data.
    public record Suggestion(Long fundId, String adjustmentDirection, BigDecimal adjustmentAmount,
                             BigDecimal estimatedShare, BigDecimal currentShare,
                             BigDecimal currentMarketValue, BigDecimal targetMarketValue) {}
    private List<Suggestion> expectedSuggestions;
}
