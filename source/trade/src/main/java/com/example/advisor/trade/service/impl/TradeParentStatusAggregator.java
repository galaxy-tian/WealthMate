package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.trade.entity.AccountRebalance;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class TradeParentStatusAggregator {

    private static final Set<String> ERROR_TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED", "IGNORED");
    private static final Set<String> ORDER_SUCCESS_STATUSES = Set.of("CONFIRMED", "SUCCESS");
    private static final Set<String> ORDER_INACTIVE_STATUSES = Set.of("CANCELLED", "REJECTED");
    private static final Set<String> ORDER_ACTIVE_RETRY_STATUSES = Set.of(
            "CREATED", "PENDING_APPROVAL", "SUBMITTED", "PROCESSING", "EXECUTING");

    private final FundingPreflight preflight;
    private final RebalanceTaskMapper rebalanceTaskMapper;
    private final AccountRebalanceMapper accountRebalanceMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final ErrorTradeRecordMapper errorTradeRecordMapper;

    @Transactional(rollbackFor = Exception.class)
    public void refreshForOrder(TradeOrder order) {
        if (order == null) {
            return;
        }
        refreshRebalanceTask(order.getTaskId());
        refreshAccountRebalance(order.getAccountRebalanceId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void refreshRebalanceTask(Long taskId) {
        if (taskId == null) {
            return;
        }
        RebalanceTask task = rebalanceTaskMapper.selectByIdForUpdate(taskId);
        if (task == null) {
            return;
        }
        List<TradeOrder> directOrders = selectDirectTaskOrders(taskId);
        if (CollectionUtils.isEmpty(directOrders)) {
            return;
        }
        String targetStatus = incompleteStage(directOrders) ? "PARTIAL_COMPLETED" : aggregateTaskStatus(directOrders);
        if (!Objects.equals(task.getStatus(), targetStatus) || !Objects.equals(task.getTaskStatus(), targetStatus)) {
            task.setStatus(targetStatus);
            task.setTaskStatus(targetStatus);
            if ("COMPLETED".equals(targetStatus)) {
                task.setCompleteTime(LocalDateTime.now());
            }
            rebalanceTaskMapper.updateById(task);
            log.info("调仓父任务状态聚合 taskId={}, targetStatus={}", taskId, targetStatus);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void refreshAccountRebalance(Long accountRebalanceId) {
        if (accountRebalanceId == null) {
            return;
        }
        AccountRebalance rebalance = accountRebalanceMapper.selectByIdForUpdate(accountRebalanceId);
        if (rebalance == null) {
            return;
        }
        List<TradeOrder> orders = tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getAccountRebalanceId, accountRebalanceId)
                .and(wrapper -> wrapper.ne(TradeOrder::getOrderType, "ERROR_RETRY").or().isNull(TradeOrder::getOrderType))
                .orderByAsc(TradeOrder::getId));
        if (CollectionUtils.isEmpty(orders)) {
            return;
        }
        String targetStatus = incompleteStage(orders) ? "PARTIAL_COMPLETED" : aggregateAccountRebalanceStatus(orders);
        if (!Objects.equals(rebalance.getStatus(), targetStatus)) {
            rebalance.setStatus(targetStatus);
            if ("COMPLETED".equals(targetStatus)) {
                rebalance.setCompletedAt(LocalDateTime.now());
            }
            accountRebalanceMapper.updateById(rebalance);
            log.info("账户调仓状态聚合 accountRebalanceId={}, targetStatus={}", accountRebalanceId, targetStatus);
        }
    }

    private boolean incompleteStage(List<TradeOrder> orders) {
        // An abandoned stage must not close the other accounts in a running portfolio task.
        if (orders.stream().anyMatch(o -> ORDER_ACTIVE_RETRY_STATUSES.contains(status(o)))) return false;
        return orders.stream().anyMatch(o -> ORDER_INACTIVE_STATUSES.contains(status(o)) && preflight.stage(o.getId()) != null);
    }

    private String aggregateTaskStatus(List<TradeOrder> orders) {
        List<TradeOrder> actionableOrders = orders.stream()
                .filter(order -> !ORDER_INACTIVE_STATUSES.contains(status(order)))
                .toList();
        if (actionableOrders.isEmpty()) {
            return orders.stream().allMatch(order -> "CANCELLED".equals(status(order))) ? "CANCELLED" : "REJECTED";
        }
        if (actionableOrders.stream().allMatch(this::orderRecoveredOrSuccessful)
                && actionableOrders.stream().noneMatch(this::hasOpenError)
                && actionableOrders.stream().noneMatch(this::hasActiveRetryOrder)) {
            return "COMPLETED";
        }
        if (actionableOrders.stream().allMatch(order -> Set.of("CREATED", "PENDING_APPROVAL").contains(status(order)))) {
            return "ORDER_GENERATED";
        }
        return "EXECUTING";
    }

    private String aggregateAccountRebalanceStatus(List<TradeOrder> orders) {
        List<TradeOrder> actionableOrders = orders.stream()
                .filter(order -> !ORDER_INACTIVE_STATUSES.contains(status(order)))
                .toList();
        if (actionableOrders.isEmpty()) {
            return orders.stream().allMatch(order -> "CANCELLED".equals(status(order))) ? "CANCELLED" : "REJECTED";
        }
        if (actionableOrders.stream().allMatch(this::orderRecoveredOrSuccessful)
                && actionableOrders.stream().noneMatch(this::hasOpenError)
                && actionableOrders.stream().noneMatch(this::hasActiveRetryOrder)) {
            return "COMPLETED";
        }
        if (actionableOrders.stream().anyMatch(order -> Set.of("PARTIAL_CONFIRMED", "FAILED").contains(status(order)))) {
            return "PARTIAL_COMPLETED";
        }
        if (actionableOrders.stream().allMatch(order -> Set.of("CREATED", "PENDING_APPROVAL").contains(status(order)))) {
            return "ORDER_GENERATED";
        }
        return "EXECUTING";
    }

    private boolean orderRecoveredOrSuccessful(TradeOrder order) {
        if (tradeOrderMapper.countUnresolvedItems(order.getId()) > 0) return false;
        String status = status(order);
        if (ORDER_SUCCESS_STATUSES.contains(status)) {
            return true;
        }
        if (!Set.of("PARTIAL_CONFIRMED", "FAILED").contains(status)) {
            return false;
        }
        return recovered(order, selectErrorRecords(order.getId()), tradeOrderMapper);
    }

    static boolean recovered(TradeOrder order, List<ErrorTradeRecord> records, TradeOrderMapper tradeOrderMapper) {
        return !CollectionUtils.isEmpty(records) && records.stream().allMatch(record -> {
            boolean settled = "RESOLVED".equals(status(record.getHandleStatus()))
                    || ("CLOSED".equals(status(record.getHandleStatus())) && record.getResolvedAt() != null);
            if (!settled || record.getRetryOrderId() == null) {
                return false;
            }
            TradeOrder retryOrder = tradeOrderMapper.selectById(record.getRetryOrderId());
            return retryOrder != null && ORDER_SUCCESS_STATUSES.contains(status(retryOrder))
                    && order.getId().equals(retryOrder.getOriginalOrderId())
                    && Objects.equals(record.getId(), retryOrder.getErrorRecordId())
                    && Objects.equals(order.getWealthAccountId(), retryOrder.getWealthAccountId())
                    && tradeOrderMapper.countUnresolvedItems(retryOrder.getId()) == 0;
        });
    }

    private boolean hasOpenError(TradeOrder order) {
        return selectErrorRecords(order.getId()).stream()
                .anyMatch(record -> !ERROR_TERMINAL_STATUSES.contains(status(record.getHandleStatus())));
    }

    private boolean hasActiveRetryOrder(TradeOrder order) {
        Long count = tradeOrderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getOriginalOrderId, order.getId())
                .eq(TradeOrder::getOrderType, "ERROR_RETRY")
                .in(TradeOrder::getStatus, ORDER_ACTIVE_RETRY_STATUSES));
        return count != null && count > 0;
    }

    private List<TradeOrder> selectDirectTaskOrders(Long taskId) {
        return tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getTaskId, taskId)
                .and(wrapper -> wrapper.ne(TradeOrder::getOrderType, "ERROR_RETRY").or().isNull(TradeOrder::getOrderType))
                .orderByAsc(TradeOrder::getId));
    }

    private List<ErrorTradeRecord> selectErrorRecords(Long orderId) {
        return errorTradeRecordMapper.selectList(new LambdaQueryWrapper<ErrorTradeRecord>()
                .eq(ErrorTradeRecord::getOrderId, orderId)
                .orderByAsc(ErrorTradeRecord::getId));
    }

    private static String status(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String status(TradeOrder order) {
        return order == null ? "" : status(order.getStatus());
    }
}
