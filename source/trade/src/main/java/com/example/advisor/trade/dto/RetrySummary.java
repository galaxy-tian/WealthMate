package com.example.advisor.trade.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/** The unit of reconciliation is one failed original delivery, never the whole portfolio. */
@Data
public class RetrySummary {
    private Long errorId, orderId, deliveryId;
    private String errorNo, orderNo, deliveryNo, originalResult, direction, blockedReason;
    private boolean shareBased, active;
    private BigDecimal originalAmount, firstAmount, failedAmount, failedShare;
    private BigDecimal filledAmount = BigDecimal.ZERO, filledShare = BigDecimal.ZERO;
    private BigDecimal reservedAmount = BigDecimal.ZERO, reservedShare = BigDecimal.ZERO;
    private BigDecimal remainingAmount, remainingShare, totalConfirmed;
    private List<Attempt> attempts = List.of();

    public boolean isComplete() {
        return blockedReason == null && !active && remainingAmount != null && remainingAmount.signum() == 0
                && (!shareBased || remainingShare.signum() == 0);
    }

    @Data
    public static class Attempt {
        private Long orderId, deliveryId, fundId;
        private String orderNo, status, deliveryNo, result, fundCode, fundName, errorReason;
        private BigDecimal applyAmount, applyShare, confirmedAmount, confirmedShare;
        private boolean linked;
    }
}
