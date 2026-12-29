package com.example.advisor.client.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClientLabelSupportTest {

    @Test
    void mapsCoreClientBusinessLabels() {
        assertEquals("风险提示", ClientLabelSupport.disclosureTypeLabel(" risk_notice "));
        assertEquals("部分确认", ClientLabelSupport.orderStatusLabel("PARTIAL_SUCCESS"));
        assertEquals("差错补单", ClientLabelSupport.tradeTypeLabel("ERROR_RETRY"));
        assertEquals("高风险", ClientLabelSupport.riskLevelLabel("R5"));
        assertEquals("其他交易", ClientLabelSupport.tradeTypeLabel(null));
    }

    @Test
    void formatsReportPeriodsFromExplicitDateOrPeriodText() {
        assertEquals("2026年第二季度", ClientLabelSupport.reportPeriodLabel("QUARTERLY", "2026Q2", null));
        assertEquals("2026年4月", ClientLabelSupport.reportPeriodLabel("MONTHLY", "2026-04", LocalDate.of(2026, 4, 1)));
    }

    @Test
    void handlesPercentAndMaskingBoundaries() {
        assertEquals(new BigDecimal("25.000000"), ClientLabelSupport.percent(new BigDecimal("1"), new BigDecimal("4")));
        assertEquals(BigDecimal.ZERO, ClientLabelSupport.percent(new BigDecimal("1"), BigDecimal.ZERO));
        assertEquals(BigDecimal.ZERO, ClientLabelSupport.safe(null));
        assertEquals("123****789", ClientLabelSupport.maskAccountNo("123456789"));
        assertEquals("123456", ClientLabelSupport.maskAccountNo("123456"));
        assertNull(ClientLabelSupport.maskAccountNo(null));
    }
}
