package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.HistoricalTradeAuditRules.BusinessKeyCandidate;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.DuplicateClassification;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.DuplicateGroupStats;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.ParentStatusResult;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.ParentStatusStats;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.TradeOrderKeyFacts;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HistoricalTradeAuditRulesTest {

    @Test
    void duplicateOrdersWithoutExecutionAreClassifiedAsSafePendingDuplicates() {
        DuplicateClassification classification = HistoricalTradeAuditRules.classifyDuplicateGroup(
                new DuplicateGroupStats(2, 0, 0, 0, 0, 0, 0));

        assertEquals(DuplicateClassification.A, classification);
    }

    @Test
    void duplicateOrdersWithMultipleSuccessfulFeeLinkedSettlementsAreP0() {
        DuplicateClassification classification = HistoricalTradeAuditRules.classifyDuplicateGroup(
                new DuplicateGroupStats(3, 3, 3, 2, 2, 0, 3));

        assertEquals(DuplicateClassification.E, classification);
    }

    @Test
    void parentWithFailedOrProcessingChildrenIsRecomputedAsExecutingWithoutWriting() {
        ParentStatusResult result = HistoricalTradeAuditRules.recomputeParentStatus(
                new ParentStatusStats("COMPLETED", 2, 2, 0, 0, 1, 1, 0));

        assertEquals("EXECUTING", result.suggestedStatus());
        assertFalse(result.safelyAutoFixable());
    }

    @Test
    void parentWithAllRecoveredChildrenCanBeSafelyCompleted() {
        ParentStatusResult result = HistoricalTradeAuditRules.recomputeParentStatus(
                new ParentStatusStats("EXECUTING", 2, 2, 0, 0, 2, 0, 0));

        assertEquals("COMPLETED", result.suggestedStatus());
        assertTrue(result.safelyAutoFixable());
    }

    @Test
    void businessKeyCandidatesCoverRebalanceAccountErrorRetryAndClientOrders() {
        BusinessKeyCandidate rebalance = HistoricalTradeAuditRules.businessKeyCandidate(
                new TradeOrderKeyFacts(10L, null, 20L, null, "REBALANCE", "TO1"));
        BusinessKeyCandidate accountRebalance = HistoricalTradeAuditRules.businessKeyCandidate(
                new TradeOrderKeyFacts(null, 30L, 20L, null, "ACCOUNT_REBALANCE", "TO2"));
        BusinessKeyCandidate retry = HistoricalTradeAuditRules.businessKeyCandidate(
                new TradeOrderKeyFacts(10L, null, 20L, 40L, "ERROR_RETRY", "ER1"));
        BusinessKeyCandidate client = HistoricalTradeAuditRules.businessKeyCandidate(
                new TradeOrderKeyFacts(null, null, 20L, null, "BUY", "TO202606150001"));

        assertEquals("REB:10:ACCOUNT:20", rebalance.candidate());
        assertEquals("AR:30", accountRebalance.candidate());
        assertEquals("ER:40", retry.candidate());
        assertEquals("CLIENT:TO202606150001", client.candidate());
    }
}
