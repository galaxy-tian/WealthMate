package com.example.advisor.trade.audit;

import java.util.Locale;
import java.util.Objects;

public final class HistoricalTradeAuditRules {

    private HistoricalTradeAuditRules() {
    }

    public static DuplicateClassification classifyDuplicateGroup(DuplicateGroupStats stats) {
        if (stats.orderCount() > 1 && stats.submittedOrderCount() == 0 && stats.deliveryOrderCount() == 0
                && stats.feeLinkedOrderCount() == 0 && stats.errorRecordCount() == 0) {
            return DuplicateClassification.A;
        }
        if (stats.orderCount() > 1 && stats.submittedOrderCount() == 1 && stats.successDeliveryOrderCount() <= 1
                && stats.sideEffectOrderCount() <= 1) {
            return DuplicateClassification.B;
        }
        if (stats.submittedOrderCount() > 1 && stats.successDeliveryOrderCount() == 1) {
            return DuplicateClassification.C;
        }
        if (stats.successDeliveryOrderCount() > 1 && stats.feeLinkedOrderCount() <= 1) {
            return DuplicateClassification.D;
        }
        if (stats.successDeliveryOrderCount() > 1 && stats.feeLinkedOrderCount() > 1) {
            return DuplicateClassification.E;
        }
        return DuplicateClassification.F;
    }

    public static ParentStatusResult recomputeParentStatus(ParentStatusStats stats) {
        if (stats.orderCount() == 0) {
            return new ParentStatusResult(stats.currentStatus(), false, "无子交易，不自动重算");
        }
        if (stats.actionableOrderCount() == 0) {
            if (stats.cancelledOrderCount() == stats.orderCount()) {
                return new ParentStatusResult("CANCELLED", true, "全部子交易已取消");
            }
            return new ParentStatusResult("REJECTED", true, "全部有效子交易已驳回或无可执行订单");
        }
        if (stats.successOrderCount() == stats.actionableOrderCount()
                && stats.openErrorCount() == 0
                && stats.activeRetryOrderCount() == 0) {
            return new ParentStatusResult("COMPLETED", true, "全部有效子交易成功且无未关闭差错");
        }
        if (stats.createdOrderCount() == stats.actionableOrderCount()) {
            return new ParentStatusResult("ORDER_GENERATED", false, "交易单已生成但尚未执行");
        }
        return new ParentStatusResult("EXECUTING", false, "存在处理中、失败、未关闭差错或活跃补单");
    }

    public static BusinessKeyCandidate businessKeyCandidate(TradeOrderKeyFacts facts) {
        if (facts.accountRebalanceId() != null) {
            return new BusinessKeyCandidate("AR:" + facts.accountRebalanceId(), "ACCOUNT_REBALANCE");
        }
        if (facts.errorRecordId() != null) {
            return new BusinessKeyCandidate("ER:" + facts.errorRecordId(), "ERROR_RETRY");
        }
        String orderType = upper(facts.orderType());
        if ("ERROR_RETRY".equals(orderType)) {
            return new BusinessKeyCandidate(null, "ERROR_RETRY_MISSING_ERROR_RECORD");
        }
        if (facts.taskId() != null && facts.wealthAccountId() != null) {
            return new BusinessKeyCandidate("REB:" + facts.taskId() + ":ACCOUNT:" + facts.wealthAccountId(), "REBALANCE_TASK_ACCOUNT");
        }
        if (facts.orderNo() != null && facts.orderNo().startsWith("TO")) {
            return new BusinessKeyCandidate("CLIENT:" + facts.orderNo(), "CLIENT_STANDALONE_ORDER");
        }
        return new BusinessKeyCandidate(null, "INSUFFICIENT_SOURCE_FIELDS");
    }

    public static String duplicateSuggestion(DuplicateClassification classification) {
        return switch (classification) {
            case A -> "后续可保留一张有效记录，取消或归档多余未执行记录";
            case B -> "后续保留真实执行记录，其余无副作用记录可取消或归档";
            case C -> "需核对失败单差错与补单后再关闭无效链路";
            case D -> "需标记重复业务链路，资产侧暂未发现多次入账证据";
            case E -> "P0，需人工核对重复入账、份额、费用并制定冲正方案";
            case F -> "证据不足，需人工确认合法性与副作用";
        };
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    public record DuplicateGroupStats(int orderCount, int submittedOrderCount, int deliveryOrderCount,
                                      int successDeliveryOrderCount, int feeLinkedOrderCount,
                                      int errorRecordCount, int sideEffectOrderCount) {
    }

    public record ParentStatusStats(String currentStatus, int orderCount, int actionableOrderCount,
                                    int cancelledOrderCount, int createdOrderCount, int successOrderCount,
                                    int openErrorCount, int activeRetryOrderCount) {
    }

    public record ParentStatusResult(String suggestedStatus, boolean safelyAutoFixable, String reason) {
    }

    public record TradeOrderKeyFacts(Long taskId, Long accountRebalanceId, Long wealthAccountId,
                                     Long errorRecordId, String orderType, String orderNo) {
    }

    public record BusinessKeyCandidate(String candidate, String reason) {
        public boolean derivable() {
            return Objects.nonNull(candidate) && !candidate.isBlank();
        }
    }

    public enum DuplicateClassification {
        A, B, C, D, E, F
    }
}
