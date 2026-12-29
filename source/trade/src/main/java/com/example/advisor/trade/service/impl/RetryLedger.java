package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.RetrySummary;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/** Reconcile evidence, not the mutable pointer to the most recent retry. Caller locks the error on writes. */
final class RetryLedger {
    static final Set<String> ACTIVE = Set.of("CREATED", "PENDING_APPROVAL", "PROCESSING", "EXECUTING", "SUBMITTED");
    private RetryLedger() {}

    static RetrySummary read(ErrorTradeRecord record, ErrorTradeRecordMapper mapper) {
        var s = mapper.originalEvidence(record.getId());
        if (s == null) {
            s = new RetrySummary();
            s.setErrorId(record.getId());
            s.setErrorNo(record.getErrorNo());
            s.setBlockedReason("原交易、交割或账户关联不完整，请复核原始凭证");
            return s;
        }
        s.setAttempts(mapper.retryEvidence(record.getId()));
        try { reconcile(s, record); }
        catch (BusinessException ex) {
            s.setBlockedReason(ex.getMessage());
            s.setRemainingAmount(null);
            s.setRemainingShare(null);
            s.setTotalConfirmed(null);
        }
        return s;
    }

    static RetrySummary checked(ErrorTradeRecord record, ErrorTradeRecordMapper mapper) {
        var s = read(record, mapper);
        if (s.getBlockedReason() != null) throw new BusinessException(409, s.getBlockedReason());
        return s;
    }

    static void reconcile(RetrySummary s, ErrorTradeRecord e) {
        // MyBatis may return the same original evidence instance twice within one transaction.
        s.setBlockedReason(null);
        s.setActive(false);
        s.setReservedAmount(BigDecimal.ZERO);
        s.setReservedShare(BigDecimal.ZERO);
        s.setFilledAmount(BigDecimal.ZERO);
        s.setFilledShare(BigDecimal.ZERO);
        if (!positive(s.getOriginalAmount()) || s.getFirstAmount() == null || s.getFirstAmount().signum() < 0
                || !positive(e.getFailedAmount()) || !positive(s.getFailedAmount()) || s.getFailedAmount().compareTo(e.getFailedAmount()) != 0
                || s.getFirstAmount().add(e.getFailedAmount()).compareTo(s.getOriginalAmount()) != 0
                || (s.isShareBased() && (!positive(e.getFailedShare()) || s.getFailedShare() == null
                    || s.getFailedShare().compareTo(e.getFailedShare()) != 0))) {
            throw new BusinessException(409, "原交割与差错金额或份额不一致，请复核");
        }
        Set<Long> seen = new HashSet<>();
        for (var a : s.getAttempts()) {
            if (!a.isLinked() || a.getOrderId() == null || a.getStatus() == null || !seen.add(a.getOrderId()) || !positive(a.getApplyAmount())
                    || (s.isShareBased() && !positive(a.getApplyShare()))) badEvidence();
            if (ACTIVE.contains(a.getStatus())) {
                if (s.isActive() || (a.getDeliveryId() != null && !"PENDING".equals(a.getResult()))
                        || ("SUBMITTED".equals(a.getStatus()) && a.getDeliveryId() == null)
                        || !a.getOrderId().equals(e.getRetryOrderId())) badEvidence();
                s.setActive(true);
                s.setReservedAmount(a.getApplyAmount());
                if (s.isShareBased()) s.setReservedShare(a.getApplyShare());
            } else if (Set.of("REJECTED", "CANCELLED").contains(a.getStatus())) {
                if (a.getDeliveryId() != null) badEvidence();
            } else if ("FAILED".equals(a.getStatus())) {
                if (a.getDeliveryId() == null || !"FAILED".equals(a.getResult()) || a.getConfirmedAmount() == null
                        || a.getConfirmedAmount().signum() != 0 || a.getConfirmedShare() == null || a.getConfirmedShare().signum() != 0) badEvidence();
            } else {
                boolean partial = "PARTIAL_CONFIRMED".equals(a.getStatus());
                if (!(partial ? "PARTIAL_SUCCESS".equals(a.getResult()) : "CONFIRMED".equals(a.getStatus()) && "SUCCESS".equals(a.getResult()))
                        || a.getDeliveryId() == null || !positive(a.getConfirmedAmount()) || !positive(a.getConfirmedShare())
                        || !s.isShareBased() && !within(a.getConfirmedAmount(), a.getApplyAmount(), partial)
                        || s.isShareBased() && !within(a.getConfirmedShare(), a.getApplyShare(), partial)) badEvidence();
                BigDecimal used = s.isShareBased() ? a.getApplyAmount().multiply(a.getConfirmedShare())
                        .divide(a.getApplyShare(),6,java.math.RoundingMode.HALF_UP) : a.getConfirmedAmount();
                s.setFilledAmount(s.getFilledAmount().add(used));
                s.setFilledShare(s.getFilledShare().add(a.getConfirmedShare()));
            }
        }
        if (e.getRetryOrderId() != null && !seen.contains(e.getRetryOrderId())) badEvidence();
        s.setRemainingAmount(balance(s.getFailedAmount(), s.getFilledAmount(), s.getReservedAmount()));
        if (s.isShareBased()) s.setRemainingShare(balance(s.getFailedShare(), s.getFilledShare(), s.getReservedShare()));
        s.setTotalConfirmed(s.getFirstAmount().add(s.getFilledAmount()));
    }

    private static boolean positive(BigDecimal n) { return n != null && n.signum() > 0; }
    private static boolean within(BigDecimal n, BigDecimal cap, boolean partial) {
        return partial ? n.compareTo(cap) < 0 : n.compareTo(cap) == 0;
    }
    private static void badEvidence() { throw new BusinessException(409, "补单关联或交割凭证不完整，请核对历史记录"); }
    private static BigDecimal balance(BigDecimal failed, BigDecimal filled, BigDecimal reserved) {
        var remaining = failed.subtract(filled).subtract(reserved);
        if (remaining.signum() < 0) throw new BusinessException(409, "补单累计确认和在途占用超过原失败上限");
        return remaining;
    }
}
