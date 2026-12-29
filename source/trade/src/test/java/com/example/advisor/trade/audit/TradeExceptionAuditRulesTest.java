package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.TradeExceptionAuditRules.AuditDecision;
import com.example.advisor.trade.audit.TradeExceptionAuditRules.ErrorChainFacts;
import com.example.advisor.trade.audit.TradeExceptionAuditRules.FeeAuditFacts;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeExceptionAuditRulesTest {

    @Test
    void failedSettlementFeeWithoutCashFlowIsIsolatedRecord() {
        AuditDecision decision = TradeExceptionAuditRules.classifyFee(new FeeAuditFacts(
                new BigDecimal("44.530000"), 0, BigDecimal.ZERO, 0, BigDecimal.ZERO,
                1, 0, true, false));

        assertEquals("FEE-B", decision.classification());
        assertEquals("P1", decision.riskLevel());
    }

    @Test
    void chargedFeeWithoutRefundIsP0() {
        AuditDecision decision = TradeExceptionAuditRules.classifyFee(new FeeAuditFacts(
                new BigDecimal("39.070000"), 1, new BigDecimal("-39.070000"), 0, BigDecimal.ZERO,
                1, 0, true, false));

        assertEquals("FEE-D", decision.classification());
        assertEquals("P0", decision.riskLevel());
    }

    @Test
    void orderLevelFeeMatchingSuccessfulPartIsReasonable() {
        boolean matches = TradeExceptionAuditRules.matchesSuccessfulFee(
                new BigDecimal("1000.000000"), new BigDecimal("0.001000"), new BigDecimal("1.000000"));
        AuditDecision decision = TradeExceptionAuditRules.classifyFee(new FeeAuditFacts(
                new BigDecimal("1.000000"), 1, new BigDecimal("-1.000000"), 0, BigDecimal.ZERO,
                1, 1, false, matches));

        assertTrue(matches);
        assertEquals("FEE-A", decision.classification());
    }

    @Test
    void retryExceedingFailedPartIsErrG() {
        AuditDecision decision = TradeExceptionAuditRules.classifyErrorChain(new ErrorChainFacts(
                false, false, false, false, false, true,
                false, false, false, true, true, false));

        assertEquals("ERR-G", decision.classification());
        assertEquals("P0", decision.riskLevel());
    }

    @Test
    void terminalErrorWithActiveRetryIsErrJ() {
        AuditDecision decision = TradeExceptionAuditRules.classifyErrorChain(new ErrorChainFacts(
                false, false, false, false, false, false,
                false, false, true, false, false, false));

        assertEquals("ERR-J", decision.classification());
    }

    @Test
    void failedDeliveryWithoutErrorRecordIsErrB() {
        AuditDecision decision = TradeExceptionAuditRules.classifyErrorChain(new ErrorChainFacts(
                true, false, false, false, false, false,
                false, false, false, false, false, false));

        assertEquals("ERR-B", decision.classification());
    }
}
