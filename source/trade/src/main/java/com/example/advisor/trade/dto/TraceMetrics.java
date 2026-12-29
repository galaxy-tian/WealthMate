package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Data
public class TraceMetrics {

    private long newTraceCompleteCount;
    private long newTraceTotalCount;
    private BigDecimal newTraceCompleteRate = BigDecimal.ZERO;
    private long historicalMissingFlowCount;
    private long historicalMissingFeeCount;

    public void calculateTraceRate() {
        if (newTraceTotalCount <= 0) {
            newTraceCompleteRate = BigDecimal.valueOf(100).setScale(2, RoundingMode.HALF_UP);
            return;
        }
        newTraceCompleteRate = BigDecimal.valueOf(newTraceCompleteCount)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(newTraceTotalCount), 2, RoundingMode.HALF_UP);
    }
}
