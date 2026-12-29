package com.example.advisor.trade.audit;

import java.math.BigDecimal;

public final class P0RepairApprovalRules {

    private P0RepairApprovalRules() {
    }

    public static EvidenceDecision classifyCashFlow(CashFlowFacts facts) {
        if (facts.hasDirectReference()) {
            return new EvidenceDecision("DIRECT", "CONFIRMED_DUPLICATE_DEBIT", "流水存在结构化交易或交割引用");
        }
        if (!facts.amountMatches() || facts.hasConflictingCandidates()) {
            return new EvidenceDecision("UNPROVEN", "UNPROVEN", "缺少结构化引用，且金额或候选集合不能唯一排除其他交易");
        }
        if (facts.fieldMatchCount() >= 6) {
            return new EvidenceDecision("STRONG_COMPOSITE", facts.debitLike()
                    ? "CONFIRMED_DUPLICATE_DEBIT" : "CONFIRMED_DUPLICATE_CREDIT", "组合证据可唯一定位业务");
        }
        if (facts.fieldMatchCount() >= 3) {
            return new EvidenceDecision("WEAK_COMPOSITE", "UNPROVEN", "组合证据不足，不能用于自动修复");
        }
        return new EvidenceDecision("UNPROVEN", "UNPROVEN", "仅存在时间、账户或类型相近的辅助证据");
    }

    public static String classifyFee(int matchingFeeFlowCount, int refundFlowCount) {
        if (matchingFeeFlowCount <= 0) {
            return "RECORD_ONLY";
        }
        if (refundFlowCount > 0) {
            return "CONFIRMED_REFUNDED";
        }
        return matchingFeeFlowCount == 1 ? "CONFIRMED_DEBIT" : "DUPLICATE_DEBIT";
    }

    public static PrecheckDecision precheck(boolean passed, boolean blocking, String evidence) {
        return new PrecheckDecision(passed, blocking && !passed, evidence);
    }

    public static String recommendedPlan(boolean associationConflict, String cashConclusion, boolean positionSafe) {
        if (associationConflict || !positionSafe || "UNPROVEN".equals(cashConclusion)) {
            return "方案三：阻断处理，暂不具备安全修复条件";
        }
        if ("CONFIRMED_DUPLICATE_DEBIT".equals(cashConclusion) || "CONFIRMED_DUPLICATE_CREDIT".equals(cashConclusion)) {
            return "方案二：资金与持仓联合冲正";
        }
        return "方案一：持仓冲正";
    }

    public record CashFlowFacts(boolean hasDirectReference, boolean amountMatches, boolean hasConflictingCandidates,
                                int fieldMatchCount, boolean debitLike, BigDecimal flowAmount) {
    }

    public record EvidenceDecision(String evidenceLevel, String conclusion, String reason) {
    }

    public record PrecheckDecision(boolean passed, boolean blocking, String evidence) {
    }
}
