package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.TradeOrderDetailResponse;
import com.example.advisor.trade.dto.TradeOrderQueryRequest;
import com.example.advisor.trade.dto.TradeOrderRejectRequest;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.entity.AccountRebalance;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.service.TradeOrderService;
import com.example.advisor.trade.support.BusinessNoAllocator;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import org.springframework.transaction.annotation.Isolation;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TradeOrderServiceImpl implements TradeOrderService {

    private final BusinessNoAllocator businessNoAllocator;
    private final RetryOrderLifecycle retries;
    private final FundingPreflight preflight;
    private final TradeCalendar calendar;

    private final TradeOrderMapper tradeOrderMapper;
    private final ExecutionPricing executionPricing;
    private final com.example.advisor.trade.service.AccountLedgerService accountLedgerService;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final AccountRebalanceMapper accountRebalanceMapper;
    private final RebalanceTaskMapper rebalanceTaskMapper;
    private final TradeParentStatusAggregator parentStatusAggregator;

    @Override
    public PageResult<TradeOrderResponse> searchOrders(TradeOrderQueryRequest request) {
        Page<TradeOrderResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<TradeOrderResponse> resultPage = tradeOrderMapper.selectOrderPage(page, request);
        return PageResult.<TradeOrderResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public TradeOrderDetailResponse getOrderDetail(Long orderId) {
        TradeOrderDetailResponse detail = tradeOrderMapper.selectOrderDetail(orderId);
        if (detail == null) {
            throw new BusinessException(404, "交易单不存在");
        }
        detail.setSchedule(executionPricing.schedule(orderId));
        detail.setErrorLinks(tradeOrderMapper.selectOrderErrors(orderId));
        detail.setItems(tradeOrderItemMapper.selectOrderItemList(orderId));
        detail.setDeliveries(deliveryOrderMapper.selectOrderDeliveryList(orderId));
        detail.setFees(feeDetailMapper.selectList(new LambdaQueryWrapper<FeeDetail>()
                .and(wrapper -> wrapper.eq(FeeDetail::getOrderId, orderId).or().eq(FeeDetail::getTradeOrderId, orderId))
                .orderByAsc(FeeDetail::getChargeDate)
                .orderByAsc(FeeDetail::getFeeDate)
                .orderByAsc(FeeDetail::getId)));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void initializeClientDeliveries(Long orderId) {
        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(orderId);
        if (order == null || !"SUBMITTED".equals(order.getStatus())
                || !("CLIENT_PURCHASE".equals(order.getSourceType()) || "CLIENT_REDEMPTION".equals(order.getSourceType()))) {
            throw new BusinessException(409, "客户委托状态异常");
        }
        var lines = orderItems(orderId);
        preflight.verify(order, lines, true);
        executionPricing.register(order);
        createDeliveries(order, lines);
    }

    private List<TradeOrderItem> orderItems(Long id) {
        return tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, id).orderByAsc(TradeOrderItem::getId));
    }

    private void requireReviewable(TradeOrder order) {
        if (!"CREATED".equals(order.getStatus()) || !("REBALANCE".equals(order.getOrderType())
                || "ACCOUNT_REBALANCE".equals(order.getOrderType()) || "ERROR_RETRY".equals(order.getOrderType()))) {
            throw new BusinessException(400, "只有待下单的调仓指令或差错补单可以下单、驳回");
        }
    }

    private void checkSource(TradeOrder order) {
        if ("ERROR_RETRY".equals(order.getOrderType())) return;
        RebalanceTask task = order.getTaskId() == null ? null : rebalanceTaskMapper.selectByIdForUpdate(order.getTaskId());
        if (task == null || !Objects.equals(order.getProductId(), task.getProductId())
                || !("ORDER_GENERATED".equals(task.getStatus()) || "EXECUTING".equals(task.getStatus()))
                || task.getApprovedBy() == null || task.getApprovedAt() == null
                || "ACCOUNT_REBALANCE".equals(task.getSourceType()) != "ACCOUNT_REBALANCE".equals(order.getOrderType())) {
            throw new BusinessException(409, "调仓任务未通过审批或已终止，请核对来源");
        }
        if ("ACCOUNT_REBALANCE".equals(order.getOrderType())) {
            AccountRebalance plan = order.getAccountRebalanceId() == null ? null
                    : accountRebalanceMapper.selectByIdForUpdate(order.getAccountRebalanceId());
            boolean linked = plan != null && (order.getId().equals(plan.getTradeOrderId()) && "ORDER_GENERATED".equals(plan.getStatus())
                    || "EXECUTING".equals(plan.getStatus()) && preflight.ownsBuy(order, plan.getTradeOrderId()));
            if (!linked || plan.getConfirmedAt() == null || !order.getWealthAccountId().equals(plan.getAccountId())
                    || !order.getProductId().equals(plan.getProductId())) {
                throw new BusinessException(409, "请核对单户方案的确认状态与关联账户");
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void submitOrder(Long orderId) {
        // Same lock order as the error desk: error record, then order. Recheck after locking.
        ErrorTradeRecord error = retries.lockSource(tradeOrderMapper.selectById(orderId));
        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(orderId);
        if (order == null) throw new BusinessException(404, "交易单不存在");
        if ("SUBMITTED".equals(order.getStatus())) return;
        requireReviewable(order);
        List<TradeOrderItem> items = orderItems(orderId);
        if (CollectionUtils.isEmpty(items)) throw new BusinessException(400, "交易单没有明细");
        if (items.stream().anyMatch(i -> !"CREATED".equals(i.getStatus()) || i.getAmount() == null
                || i.getAmount().signum() <= 0 || !("BUY".equals(i.getDirection()) || "SELL".equals(i.getDirection())))) {
            throw new BusinessException(409, "明细状态、方向或金额异常，不能下单");
        }
        checkSource(order);
        order.setSubmittedAt(calendar.instructionTime());
        preflight.verify(order, items, false);
        if ("ERROR_RETRY".equals(order.getOrderType())) retries.validate(error, order, items);
        order.setStatus("SUBMITTED");
        int orderUpdateCount = tradeOrderMapper.updateById(order);
        if (orderUpdateCount != 1) {
            throw new BusinessException(500, "交易单提交失败");
        }

        for (TradeOrderItem item : items) {
            item.setStatus("SUBMITTED");
            int itemUpdateCount = tradeOrderItemMapper.updateById(item);
            if (itemUpdateCount != 1) {
                throw new BusinessException(500, "交易单明细提交失败");
            }
        }
        executionPricing.register(order);
        createDeliveries(order, items);
        if (error != null) retries.submitted(error);
        parentStatusAggregator.refreshForOrder(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long submitSellStage(Long id) {
        var o = tradeOrderMapper.selectByIdForUpdate(id);
        if (o == null) throw new BusinessException(404, "交易单不存在");
        var existing = preflight.stage(id);
        if (existing != null && existing.sellId() == id) return existing.buyId();
        requireReviewable(o);
        checkSource(o);
        Long child = preflight.split(o);
        submitOrder(id);
        return child;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void rejectOrder(TradeOrderRejectRequest request) {
        rejectOrder(request.getOrderId(), request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void rejectOrder(Long orderId, TradeOrderRejectRequest request) {
        ErrorTradeRecord error = retries.lockSource(tradeOrderMapper.selectById(orderId));
        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(404, "交易单不存在");
        }
        requireReviewable(order);
        if (request == null || !StringUtils.hasText(request.getRejectReason()) || request.getRejectReason().isBlank()) {
            throw new BusinessException(400, "驳回原因不能为空");
        }
        if (request.getOrderId() != null && !orderId.equals(request.getOrderId()))
            throw new BusinessException(400, "驳回订单编号不一致");
        if (request.getRejectReason().length() > 500) throw new BusinessException(400, "驳回原因最多 500 字");

        if ("ERROR_RETRY".equals(order.getOrderType())) retries.rejected(error, order, request.getRejectReason().strip());
        order.setStatus("REJECTED");
        order.setRejectReason(request.getRejectReason().strip());
        int orderUpdateCount = tradeOrderMapper.updateById(order);
        if (orderUpdateCount != 1) {
            throw new BusinessException(500, "交易单驳回失败");
        }

        List<TradeOrderItem> items = tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, orderId)
                .orderByAsc(TradeOrderItem::getId));
        for (TradeOrderItem item : items) {
            if (!"CREATED".equals(item.getStatus())) throw new BusinessException(409, "交易明细状态异常");
            item.setStatus("REJECTED");
            if (tradeOrderItemMapper.updateById(item) != 1) throw new BusinessException(409, "交易明细驳回失败");
        }

        parentStatusAggregator.refreshForOrder(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void cancelOrder(Long orderId) {
        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(404, "交易单不存在");
        }
        if (Set.of("CONFIRMED", "SUCCESS", "PARTIAL_CONFIRMED", "FAILED", "REJECTED", "CANCELLED").contains(order.getStatus())) {
            throw new BusinessException(400, "已终态交易单不能取消");
        }
        if ("ERROR_RETRY".equals(order.getOrderType())) throw new BusinessException(400, "差错补单请在下单前填写原因驳回");
        if ("REBALANCE".equals(order.getOrderType()) && !"CREATED".equals(order.getStatus()))
            throw new BusinessException(400, "已下单的组合调仓指令不能直接取消");
        if ("ACCOUNT_REBALANCE".equals(order.getOrderType()) && !"CREATED".equals(order.getStatus())) {
            throw new BusinessException(400, "仅待下单的账户调仓交易单可取消原单，请刷新后核对状态");
        }
        if ("SUBMITTED".equals(order.getStatus())) executionPricing.requireUnclaimed(orderId);
        if ("CLIENT_PURCHASE".equals(order.getSourceType()) && "BUY".equals(order.getOrderType())) {
            accountLedgerService.releaseCancelledPurchase(order);
        }
        order.setStatus("CANCELLED");
        tradeOrderMapper.updateById(order);
        List<TradeOrderItem> items = tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, orderId));
        for (TradeOrderItem item : items) {
            item.setStatus("CANCELLED");
            tradeOrderItemMapper.updateById(item);
        }
        List<DeliveryOrder> deliveries = deliveryOrderMapper.selectList(new LambdaQueryWrapper<DeliveryOrder>()
                .eq(DeliveryOrder::getOrderId, orderId)
                .eq(DeliveryOrder::getResult, "PENDING"));
        for (DeliveryOrder delivery : deliveries) {
            delivery.setResult("CANCELLED");
            delivery.setConfirmedAt(LocalDateTime.now());
            deliveryOrderMapper.updateById(delivery);
        }
        parentStatusAggregator.refreshForOrder(order);
    }

    @Override
    public List<com.example.advisor.trade.dto.DeliveryOrderResponse> listSettlements(Long orderId) {
        if (tradeOrderMapper.selectById(orderId) == null) {
            throw new BusinessException(404, "交易单不存在");
        }
        return deliveryOrderMapper.selectOrderDeliveryList(orderId);
    }

    private void createDeliveries(TradeOrder order, List<TradeOrderItem> items) {
        if (items.isEmpty()) throw new BusinessException(400, "交易单没有明细");
        if (deliveryOrderMapper.selectCount(new LambdaQueryWrapper<DeliveryOrder>()
                .eq(DeliveryOrder::getOrderId, order.getId())) > 0) {
            throw new BusinessException(409, "已有交割记录，不能重复生成");
        }
        List<DeliveryOrder> deliveries = new ArrayList<>(items.size());
        for (TradeOrderItem item : items) {
            DeliveryOrder delivery = new DeliveryOrder();
            delivery.setDeliveryNo(businessNoAllocator.nextSettlementNo());
            delivery.setOrderId(order.getId());
            delivery.setOrderItemId(item.getId());
            delivery.setWealthAccountId(order.getWealthAccountId());
            delivery.setFundId(item.getFundId());
            delivery.setDirection(item.getDirection());
            delivery.setResult("PENDING");
            delivery.setConfirmedAt(LocalDateTime.now());
            deliveries.add(delivery);
        }
        int inserted = deliveryOrderMapper.batchInsert(deliveries);
        if (inserted != deliveries.size()) {
            throw new BusinessException(500, "待确认交割单生成失败");
        }
    }
}
