package com.example.advisor.trade.audit;

import java.math.BigDecimal;
import java.util.Objects;

public final class TradeExceptionAuditRules {

    private static final BigDecimal TOLERANCE = new BigDecimal("0.000001");

    private TradeExceptionAuditRules() {
    }

    public static AuditDecision classifyFee(FeeAuditFacts facts) {
        if (facts.duplicateFeeCount() > 1) {
            return new AuditDecision("FEE-E", "P0", "疑似重复收费，本阶段不自动处理；需人工核对业务维度和收费依据");
        }
        if (facts.cashFlowCount() > 0 && facts.refundFlowCount() > 0
                && abs(facts.refundFlowAmount()).compareTo(abs(facts.cashFlowAmount())) >= 0) {
            return new AuditDecision("FEE-C", "P2", "已发现扣款及退款/冲正候选流水；需保留审计证据");
        }
        if (facts.cashFlowCount() > 0 && facts.successfulDetailCount() > 0
                && !facts.linkedDirectlyToFailedDelivery() && facts.feeMatchesSuccessfulPart()) {
            return new AuditDecision("FEE-A", "P2", "费用与成功交割部分匹配，按误报归档");
        }
        if (facts.cashFlowCount() > 0) {
            return new AuditDecision("FEE-D", "P0", "已发现费用流水但未发现退款/冲正，本阶段不得自动退款；需人工财务确认");
        }
        if (facts.feeAmount() != null) {
            return new AuditDecision("FEE-B", "P1", "仅发现费用记录，未发现可关联资金流水；下一阶段可审批后标记无资金影响或作废");
        }
        return new AuditDecision("FEE-F", "P1", "费用、流水或历史余额证据不足，需人工补证");
    }

    public static AuditDecision classifyErrorChain(ErrorChainFacts facts) {
        if (facts.retryAmountAbnormal()) {
            return new AuditDecision("ERR-G", facts.retryHasActualSettlementImpact() ? "P0" : "P1",
                    "补单金额或份额超过失败部分；不得自动修复，需人工核对资金和持仓影响");
        }
        if (facts.duplicateEffectiveRetry()) {
            return new AuditDecision("ERR-F", "P0", "同一失败部分存在重复有效补单；需人工核对是否重复交易");
        }
        if (facts.terminalErrorWithActiveRetry()) {
            return new AuditDecision("ERR-J", "P0", "差错已终态但仍存在活跃补单；需人工冻结后核查");
        }
        if (facts.retryFailedButErrorTerminal()) {
            return new AuditDecision("ERR-I", "P0", "补单失败但差错终态；需人工核对失败部分是否遗漏");
        }
        if (facts.retryConfirmedButErrorOpen()) {
            return new AuditDecision("ERR-H", "P1", "补单成功但差错未解决；可在确认后同步状态");
        }
        if (facts.retryMissingTraceability()) {
            return new AuditDecision("ERR-K", facts.retryHasActualSettlementImpact() ? "P0" : "P1",
                    "补单缺少原交易、原交割或差错记录；需人工确认来源链路");
        }
        if (facts.failedDeliveryMissingErrorRecord()) {
            return new AuditDecision("ERR-B", "P1", "失败或部分失败交割未发现差错记录；需确认是否补建差错或登记无需处理原因");
        }
        if (facts.successDeliveryHasErrorRecord()) {
            return new AuditDecision("ERR-C", "P2", "成功交割存在差错记录；需排除历史状态修正或错误关联");
        }
        if (facts.duplicateErrorRecord()) {
            return new AuditDecision("ERR-D", "P1", "同一失败事实存在重复差错记录；需人工合并链路");
        }
        if (facts.missingRetryOrder()) {
            return new AuditDecision("ERR-E", "P1", "差错已选择补单方案但未发现有效补单；需运营补齐处理");
        }
        if (facts.completeResolvedChain()) {
            return new AuditDecision("ERR-A", "P2", "差错、补单和二次交割链路完整且已解决");
        }
        return new AuditDecision("ERR-L", "P1", "证据不足，需补充链路字段或历史交割证据");
    }

    public static boolean matchesSuccessfulFee(BigDecimal successfulAmount, BigDecimal feeRate, BigDecimal feeAmount) {
        if (successfulAmount == null || feeRate == null || feeAmount == null || feeRate.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        return successfulAmount.multiply(feeRate).subtract(feeAmount).abs().compareTo(TOLERANCE) <= 0;
    }

    private static BigDecimal abs(BigDecimal value) {
        return Objects.requireNonNullElse(value, BigDecimal.ZERO).abs();
    }

    public record FeeAuditFacts(BigDecimal feeAmount, int cashFlowCount, BigDecimal cashFlowAmount,
                                int refundFlowCount, BigDecimal refundFlowAmount, int duplicateFeeCount,
                                int successfulDetailCount, boolean linkedDirectlyToFailedDelivery,
                                boolean feeMatchesSuccessfulPart) {
    }

    public record ErrorChainFacts(boolean failedDeliveryMissingErrorRecord, boolean successDeliveryHasErrorRecord,
                                  boolean duplicateErrorRecord, boolean missingRetryOrder,
                                  boolean duplicateEffectiveRetry, boolean retryAmountAbnormal,
                                  boolean retryConfirmedButErrorOpen, boolean retryFailedButErrorTerminal,
                                  boolean terminalErrorWithActiveRetry, boolean retryMissingTraceability,
                                  boolean retryHasActualSettlementImpact, boolean completeResolvedChain) {
    }

    public record AuditDecision(String classification, String riskLevel, String suggestedAction) {
    }
}
