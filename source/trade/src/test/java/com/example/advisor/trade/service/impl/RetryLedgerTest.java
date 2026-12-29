package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.ErrorTradeActionRequest;
import com.example.advisor.trade.dto.RetrySummary;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RetryLedgerTest {
    private final RetrySummary s = new RetrySummary();
    private final ErrorTradeRecord e = new ErrorTradeRecord();
    private final RetrySummary.Attempt a = new RetrySummary.Attempt();
    RetryLedgerTest() {
        e.setFailedAmount(BigDecimal.valueOf(400)); e.setRetryOrderId(3L);
        s.setFailedAmount(e.getFailedAmount()); s.setOriginalAmount(BigDecimal.valueOf(1000)); s.setFirstAmount(BigDecimal.valueOf(600));
        a.setOrderId(3L); a.setDeliveryId(73L); a.setLinked(true); a.setApplyAmount(e.getFailedAmount()); a.setResult("PARTIAL_SUCCESS");
        a.setStatus("PARTIAL_CONFIRMED"); a.setConfirmedAmount(BigDecimal.valueOf(150)); a.setConfirmedShare(BigDecimal.valueOf(160));
        s.setAttempts(List.of(a));
    }
    @Test void partialIsTerminalAndRepeatedReadsDoNotAccumulate() {
        RetryLedger.reconcile(s,e); RetryLedger.reconcile(s,e);
        assertEquals(BigDecimal.valueOf(250),s.getRemainingAmount()); assertFalse(s.isActive());
        assertEquals(BigDecimal.valueOf(750),s.getTotalConfirmed());
        var request = new ErrorTradeActionRequest();request.setAdjustedAmount(new BigDecimal("250.01"));
        assertThrows(BusinessException.class,()->RetryQuantity.of(s,request,BigDecimal.ONE));
        request.setAdjustedAmount(BigDecimal.valueOf(250));
        assertEquals(new BigDecimal("125.000000"),RetryQuantity.of(s,request,BigDecimal.valueOf(2)).shares());
    }
    @Test void fullReservationDoesNotResolve() {
        a.setStatus("CREATED"); a.setDeliveryId(null); a.setResult(null); a.setConfirmedAmount(null); a.setConfirmedShare(null);
        RetryLedger.reconcile(s,e);
        assertTrue(s.isActive()); assertFalse(s.isComplete()); assertEquals(BigDecimal.ZERO,s.getRemainingAmount());
        assertEquals(BigDecimal.valueOf(600),s.getTotalConfirmed());
    }
    @Test void refuseMissingCrossAccountOrDuplicateEvidence() {
        a.setLinked(false); assertThrows(BusinessException.class,()->RetryLedger.reconcile(s,e));
        a.setLinked(true); s.setAttempts(List.of(a,a)); assertThrows(BusinessException.class,()->RetryLedger.reconcile(s,e));
        s.setAttempts(List.of()); assertThrows(BusinessException.class,()->RetryLedger.reconcile(s,e));
    }
    @Test void onlyAProvenFailedReportReleasesAllCapacity() {
        a.setStatus("FAILED"); a.setResult("FAILED");
        a.setConfirmedAmount(BigDecimal.ZERO); a.setConfirmedShare(BigDecimal.ZERO);
        RetryLedger.reconcile(s,e);
        assertFalse(s.isActive()); assertFalse(s.isComplete()); assertEquals(s.getFailedAmount(),s.getRemainingAmount());
        a.setDeliveryId(null); assertThrows(BusinessException.class,()->RetryLedger.reconcile(s,e));
    }
    @Test void capSellSharesAndDeriveConsistentAmount() {
        s.setShareBased(true);s.setFailedShare(BigDecimal.valueOf(200));e.setFailedShare(s.getFailedShare());
        a.setApplyShare(s.getFailedShare());a.setConfirmedShare(BigDecimal.valueOf(75));RetryLedger.reconcile(s,e);
        assertEquals(BigDecimal.valueOf(125),s.getRemainingShare());
        var request = new ErrorTradeActionRequest(); request.setAdjustedShare(new BigDecimal("125.000001"));
        assertThrows(BusinessException.class,()->RetryQuantity.of(s,request,null));
        request.setAdjustedShare(BigDecimal.TEN);assertEquals(new BigDecimal("20.000000"),RetryQuantity.of(s,request,null).amount());
    }
}
