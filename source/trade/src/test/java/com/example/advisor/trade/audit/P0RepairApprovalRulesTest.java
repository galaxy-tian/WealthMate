package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.P0RepairApprovalRules.CashFlowFacts;
import com.example.advisor.trade.audit.P0RepairApprovalRules.EvidenceDecision;
import com.example.advisor.trade.audit.P0RepairApprovalRules.PrecheckDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class P0RepairApprovalRulesTest {

    @Test
    void cashFlowWithoutDirectReferenceAndAmountConflictIsUnproven() {
        EvidenceDecision decision = P0RepairApprovalRules.classifyCashFlow(new CashFlowFacts(
                false, false, true, 3, true, new BigDecimal("3060.000000")));

        assertEquals("UNPROVEN", decision.evidenceLevel());
        assertEquals("UNPROVEN", decision.conclusion());
    }

    @Test
    void feeWithoutMatchingCashFlowIsRecordOnly() {
        assertEquals("RECORD_ONLY", P0RepairApprovalRules.classifyFee(0, 0));
    }

    @Test
    void blockingPrecheckOnlyBlocksWhenItFails() {
        PrecheckDecision decision = P0RepairApprovalRules.precheck(false, true, "cash evidence is UNPROVEN");

        assertTrue(decision.blocking());
        assertEquals("cash evidence is UNPROVEN", decision.evidence());
    }

    @Test
    void associationConflictRecommendsBlockedPlan() {
        String plan = P0RepairApprovalRules.recommendedPlan(true, "UNPROVEN", true);

        assertEquals("方案三：阻断处理，暂不具备安全修复条件", plan);
    }
}
