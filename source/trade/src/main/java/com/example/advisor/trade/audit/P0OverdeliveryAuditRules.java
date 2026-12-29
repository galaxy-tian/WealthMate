package com.example.advisor.trade.audit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class P0OverdeliveryAuditRules {

    private P0OverdeliveryAuditRules() {
    }

    public static List<OverdeliveryAllocation> allocateOverdelivery(BigDecimal failedAmount,
                                                                    BigDecimal failedShare,
                                                                    List<SettlementSlice> slices) {
        BigDecimal remainingAmount = positive(failedAmount);
        BigDecimal remainingShare = positive(failedShare);
        List<OverdeliveryAllocation> allocations = new ArrayList<>(slices.size());
        for (SettlementSlice slice : slices) {
            BigDecimal confirmedAmount = positive(slice.confirmedAmount());
            BigDecimal confirmedShare = positive(slice.confirmedShare());
            BigDecimal legalAmount = confirmedAmount.min(remainingAmount);
            BigDecimal legalShare = confirmedShare.min(remainingShare);
            BigDecimal overAmount = confirmedAmount.subtract(legalAmount).max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
            BigDecimal overShare = confirmedShare.subtract(legalShare).max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
            allocations.add(new OverdeliveryAllocation(
                    slice.auditNo(),
                    slice.deliveryId(),
                    slice.fundId(),
                    slice.fundCode(),
                    legalAmount.setScale(6, RoundingMode.HALF_UP),
                    legalShare.setScale(6, RoundingMode.HALF_UP),
                    overAmount,
                    overShare));
            remainingAmount = remainingAmount.subtract(legalAmount).max(BigDecimal.ZERO);
            remainingShare = remainingShare.subtract(legalShare).max(BigDecimal.ZERO);
        }
        return allocations;
    }

    public static PositionImpact classifyPosition(PositionImpactFacts facts) {
        if (!facts.hasSettlementEvidence() || !facts.hasCurrentPositionEvidence()) {
            return new PositionImpact("POSITION-E", null, "缺少交割入账或当前持仓证据");
        }
        BigDecimal overShare = positive(facts.overShare());
        if (overShare.compareTo(BigDecimal.ZERO) == 0) {
            return new PositionImpact("POSITION-A", BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP), "交割累计未形成超额份额");
        }
        BigDecimal remaining = overShare.subtract(positive(facts.subsequentSellShare()))
                .max(BigDecimal.ZERO)
                .setScale(6, RoundingMode.HALF_UP);
        if (remaining.compareTo(BigDecimal.ZERO) == 0) {
            return new PositionImpact("POSITION-C", remaining, "超额份额已被后续成功赎回或卖出完全覆盖");
        }
        if (remaining.compareTo(overShare) < 0) {
            return new PositionImpact("POSITION-D", remaining, "后续成功赎回或卖出覆盖了部分超额份额");
        }
        if (positive(facts.currentShare()).compareTo(remaining) >= 0) {
            return new PositionImpact("POSITION-B", remaining, "超额份额已写入持仓且当前持仓足以承载差异");
        }
        return new PositionImpact("POSITION-E", remaining, "当前持仓低于拟冲正份额，缺少份额批次证据");
    }

    public static String classifyCash(boolean hasExactLinkedFlowEvidence, boolean hasRefundOrReversal, BigDecimal exactDifference) {
        if (!hasExactLinkedFlowEvidence) {
            return "CASH-E";
        }
        BigDecimal difference = positive(exactDifference);
        if (difference.compareTo(BigDecimal.ZERO) == 0) {
            return hasRefundOrReversal ? "CASH-C" : "CASH-A";
        }
        return hasRefundOrReversal ? "CASH-D" : "CASH-B";
    }

    public static DryRunDecision dryRunDecision(String positionClass, String cashClass) {
        boolean autoExecutable = ("POSITION-A".equals(positionClass) || "POSITION-C".equals(positionClass))
                && ("CASH-A".equals(cashClass) || "CASH-C".equals(cashClass));
        String reason = autoExecutable
                ? "仅需状态或关联类修正，可进入自动化修复审批"
                : "存在真实持仓影响或现金证据不足，必须人工审批";
        return new DryRunDecision(autoExecutable, reason);
    }

    public static String scene(String positionClass, String cashClass) {
        if ("CASH-E".equals(cashClass) || "POSITION-E".equals(positionClass)) {
            return "SCENE-G";
        }
        if ("POSITION-D".equals(positionClass) || "CASH-D".equals(cashClass)) {
            return "SCENE-F";
        }
        if ("POSITION-C".equals(positionClass) && ("CASH-A".equals(cashClass) || "CASH-C".equals(cashClass))) {
            return "SCENE-E";
        }
        if ("POSITION-B".equals(positionClass) && "CASH-A".equals(cashClass)) {
            return "SCENE-B";
        }
        if ("POSITION-A".equals(positionClass) && "CASH-B".equals(cashClass)) {
            return "SCENE-C";
        }
        if ("POSITION-B".equals(positionClass) && "CASH-B".equals(cashClass)) {
            return "SCENE-D";
        }
        return "SCENE-G";
    }

    private static BigDecimal positive(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP)
                : value.max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
    }

    public record SettlementSlice(String auditNo, Long deliveryId, Long fundId, String fundCode,
                                  BigDecimal confirmedAmount, BigDecimal confirmedShare) {
    }

    public record OverdeliveryAllocation(String auditNo, Long deliveryId, Long fundId, String fundCode,
                                         BigDecimal legalAmount, BigDecimal legalShare,
                                         BigDecimal overAmount, BigDecimal overShare) {
    }

    public record PositionImpactFacts(BigDecimal overShare, BigDecimal subsequentSellShare, BigDecimal currentShare,
                                      boolean hasSettlementEvidence, boolean hasCurrentPositionEvidence) {
    }

    public record PositionImpact(String classification, BigDecimal remainingShare, String reason) {
    }

    public record DryRunDecision(boolean autoExecutable, String reason) {
    }
}
