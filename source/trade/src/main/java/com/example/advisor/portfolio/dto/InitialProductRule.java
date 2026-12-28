package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/** Rates in decimal form, distinct from the percentage display in the editor. */
public record InitialProductRule(
    @NotNull @PositiveOrZero BigDecimal minBuyAmount,
    @NotNull @PositiveOrZero BigDecimal minAppendAmount,
    @NotNull @PositiveOrZero BigDecimal minRedeemAmount,
    @NotNull @Min(0) Integer lockPeriodDays,
    @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal buyFeeRate,
    @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal redeemFeeRate,
    @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal advisoryFeeRate,
    @NotNull @Min(0) @Max(30) Integer buyConfirmDays,
    @NotNull @Min(0) @Max(30) Integer redeemConfirmDays,
    @Size(max=500) String feeRule,
    @Size(max=500) String redeemRule
){}
