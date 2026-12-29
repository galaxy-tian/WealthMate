package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.OverdeliveryAllocation;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.PositionImpact;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.PositionImpactFacts;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.SettlementSlice;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class P0OverdeliveryAuditRulesTest {

    @Test
    void err062OverdeliveryAllocationMatchesConfirmedExcess() {
        List<OverdeliveryAllocation> allocations = P0OverdeliveryAuditRules.allocateOverdelivery(
                new BigDecimal("6187.500000"),
                new BigDecimal("4812.927816"),
                List.of(
                        new SettlementSlice("ERR-062", 689L, 5L, "F000004",
                                new BigDecimal("6675.000000"), new BigDecimal("6465.517241")),
                        new SettlementSlice("ERR-062", 690L, 6L, "F000005",
                                new BigDecimal("6885.000000"), new BigDecimal("6617.011052")),
                        new SettlementSlice("ERR-062", 691L, 7L, "F000006",
                                new BigDecimal("7095.000000"), new BigDecimal("6766.164410"))));

        assertEquals(new BigDecimal("14467.500000"), allocations.stream()
                .map(OverdeliveryAllocation::overAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(new BigDecimal("15035.764887"), allocations.stream()
                .map(OverdeliveryAllocation::overShare)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void err063OverdeliveryAllocationHandlesPartialSuccessChronologically() {
        List<OverdeliveryAllocation> allocations = P0OverdeliveryAuditRules.allocateOverdelivery(
                new BigDecimal("6187.500000"),
                new BigDecimal("4812.927816"),
                List.of(
                        new SettlementSlice("ERR-063", 671L, 13L, "F000012",
                                new BigDecimal("5602.800000"), new BigDecimal("5370.782208")),
                        new SettlementSlice("ERR-063", 672L, 14L, "F000013",
                                new BigDecimal("5796.000000"), new BigDecimal("5513.174165"))));

        assertEquals(new BigDecimal("5211.300000"), allocations.stream()
                .map(OverdeliveryAllocation::overAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(new BigDecimal("6071.028557"), allocations.stream()
                .map(OverdeliveryAllocation::overShare)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void positionImpactBecomesPartialWhenLaterSellConsumesPartOfExcess() {
        PositionImpact impact = P0OverdeliveryAuditRules.classifyPosition(new PositionImpactFacts(
                new BigDecimal("6617.011052"), new BigDecimal("1802.018265"),
                new BigDecimal("29264.776539"), true, true));

        assertEquals("POSITION-D", impact.classification());
        assertEquals(new BigDecimal("4814.992787"), impact.remainingShare());
    }

    @Test
    void dryRunIsNotAutoExecutableWhenCashEvidenceIsInsufficient() {
        P0OverdeliveryAuditRules.DryRunDecision decision =
                P0OverdeliveryAuditRules.dryRunDecision("POSITION-B", "CASH-E");

        assertFalse(decision.autoExecutable());
        assertEquals("SCENE-G", P0OverdeliveryAuditRules.scene("POSITION-B", "CASH-E"));
    }
}
