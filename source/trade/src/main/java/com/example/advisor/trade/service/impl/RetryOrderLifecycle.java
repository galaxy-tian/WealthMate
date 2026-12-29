package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.trade.entity.*;
import com.example.advisor.trade.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/** Shared by both entry points, inside the order submission transaction. */
@Component
@RequiredArgsConstructor
class RetryOrderLifecycle {
    private final ErrorTradeRecordMapper records;
    private final ErrorTradeHandleLogMapper logs;
    private final ErrorHandlingTaskMapper legacy;
    private final TradeOrderMapper orders;
    private final TradeOrderItemMapper items;
    private final WealthAccountMapper accounts;
    private final FundMapper funds;
    private final RetryClientPosting clients;

    ErrorTradeRecord lockSource(TradeOrder order) {
        if (order == null || !"ERROR_RETRY".equals(order.getOrderType()) || order.getErrorRecordId() == null) return null;
        return records.selectByIdForUpdate(order.getErrorRecordId());
    }

    void validate(ErrorTradeRecord e, TradeOrder order, List<TradeOrderItem> lines) {
        if (e == null || !"RETRY_ORDER_CREATED".equals(e.getHandleStatus()) || lines.size() != 1
                || !order.getId().equals(e.getRetryOrderId()) || !e.getId().equals(order.getErrorRecordId())
                || !e.getOrderId().equals(order.getOriginalOrderId()) || !e.getSettlementId().equals(order.getOriginalDeliveryId())
                || !e.getAccountId().equals(order.getWealthAccountId()) || !e.getProductId().equals(order.getProductId())) {
            throw new BusinessException(409, "补单与当前差错不一致，不能下发");
        }
        var original = orders.selectById(e.getOrderId());
        var source = items.selectById(e.getOrderDetailId());
        var line = lines.get(0);
        Long target = e.getReplacementFundId() == null ? e.getOriginalFundId() : e.getReplacementFundId();
        if (original == null || source == null || !e.getOrderId().equals(source.getOrderId())
                || !Objects.equals(original.getTaskId(), order.getTaskId())
                || !e.getAccountId().equals(original.getWealthAccountId()) || !e.getProductId().equals(original.getProductId())
                || !e.getOriginalFundId().equals(source.getFundId()) || !target.equals(line.getFundId())
                || !line.getDirection().equals(source.getDirection()) || e.getFailedAmount() == null
                || line.getAmount().compareTo(e.getFailedAmount()) > 0
                || !("FAILED".equals(source.getStatus()) || "PARTIAL_CONFIRMED".equals(source.getStatus()))) {
            throw new BusinessException(409, "原单、失败明细或可补金额已变更，请重新核对");
        }
        var account = accounts.selectById(e.getAccountId());
        var fund = funds.selectById(target);
        var from = funds.selectById(e.getOriginalFundId());
        if (account == null || !"ACTIVE".equals(account.getStatus()) || !e.getProductId().equals(account.getProductId())
                || fund == null || !Integer.valueOf(1).equals(fund.getStatus())
                || (!target.equals(e.getOriginalFundId()) && (!ErrorHandlingServiceImpl.sameFundType(from, fund)
                    || !ErrorHandlingServiceImpl.withinRisk(from, fund)))) {
            throw new BusinessException(409, "补单账户或基金已不符合交易条件");
        }
        var evidence = RetryLedger.checked(e, records);
        if (!evidence.isActive()) throw new BusinessException(409, "请复核补单在途额度");
        clients.reserve(original, order, line);
    }

    void settled(ErrorTradeRecord record, TradeOrder order) {
        var evidence = RetryLedger.checked(record, records);
        String state = evidence.isComplete() ? "RESUBMITTED" : evidence.getFilledAmount().signum() > 0 ? "PARTIAL_RESOLVED" : "OPEN";
        transition(record, state, "RETRY_SETTLED", "补单 " + order.getOrderNo() + " 已回报，累计补成 "
                + evidence.getFilledAmount().toPlainString() + " 元，剩余 " + evidence.getRemainingAmount().toPlainString() + " 元");
    }

    void submitted(ErrorTradeRecord record) {
        transition(record, "RESUBMITTED", "RESUBMIT", "差错补单已重新下发");
    }

    void rejected(ErrorTradeRecord record, TradeOrder order, String reason) {
        if (record == null || !"RETRY_ORDER_CREATED".equals(record.getHandleStatus())
                || !order.getId().equals(record.getRetryOrderId()) || !record.getOrderId().equals(order.getOriginalOrderId()))
            throw new BusinessException(409, "当前差错已变化，请刷新后核对");
        // Keep the rejected ER for traceability, but release the active slot for a new instruction.
        order.setBusinessKey("REJECTED:ER:" + order.getId());
        record.setHandleOpinion(reason);
        transition(record, "OPEN", "REJECT_RETRY", reason);
    }

    private void transition(ErrorTradeRecord record, String state, String action, String opinion) {
        var actor = WorkspaceAccess.requireOperator();
        var log = new ErrorTradeHandleLog();
        log.setErrorRecordId(record.getId());
        log.setOperationType(action);
        log.setBeforeStatus(record.getHandleStatus());
        log.setAfterStatus(state);
        log.setOriginalFundId(record.getOriginalFundId());
        log.setReplacementFundId(record.getReplacementFundId());
        log.setOperatorName(actor.name());
        log.setOperationContent(opinion);
        record.setHandleStatus(state);
        record.setHandlerId(actor.id());
        record.setHandlerName(actor.name());
        if (records.updateById(record) != 1 || logs.insert(log) != 1)
            throw new BusinessException(409, "差错状态更新失败");
        var task = legacy.selectOne(new LambdaQueryWrapper<ErrorHandlingTask>()
                .eq(ErrorHandlingTask::getDeliveryOrderId, record.getSettlementId()).orderByDesc(ErrorHandlingTask::getId).last("LIMIT 1"));
        if (task != null) {
            task.setStatus("OPEN".equals(state) ? "PENDING" : state);
            task.setReplacementFundId(record.getReplacementFundId());
            if (legacy.updateById(task) != 1) throw new BusinessException(409, "差错任务更新失败");
        }
    }
}
