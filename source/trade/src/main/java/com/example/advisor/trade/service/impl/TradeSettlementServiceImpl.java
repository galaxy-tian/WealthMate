package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.client.entity.ClientMessage;
import com.example.advisor.client.mapper.ClientMessageMapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.dto.SettlementConfirmItemRequest;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.ErrorHandlingTask;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorHandlingTaskMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.PositionChangeLogMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.service.ErrorHandlingService;
import com.example.advisor.trade.service.TradeSettlementService;
import com.example.advisor.trade.support.BusinessNoGenerator;
import com.example.advisor.trade.support.BusinessNoAllocator;
import com.example.advisor.trade.support.LedgerTraceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TradeSettlementServiceImpl implements TradeSettlementService {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;

    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final BusinessNoAllocator businessNoAllocator;
    private final ErrorHandlingTaskMapper errorHandlingTaskMapper;
    private final ErrorTradeRecordMapper errorTradeRecordMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final PositionChangeLogMapper positionChangeLogMapper;
    private final FundMapper fundMapper;
    private final FundNavMapper fundNavMapper;
    private final PortfolioProductRuleMapper portfolioProductRuleMapper;
    private final AccountLedgerService accountLedgerService;
    private final ErrorHandlingService errorHandlingService;
    private final ClientMessageMapper clientMessageMapper;
    private final TradeParentStatusAggregator parentStatusAggregator;
    private final RetryOrderLifecycle retries;
    private final RetryClientPosting retryClients;
    private final ExecutionPricing executionPricing;
    private final FundCharges fundCharges;
    private final TradeFunding funding;
    private final TradeCalendar calendar;

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void confirmSettlement(SettlementConfirmRequest request) {
        confirm(request,false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void confirmChannelSettlement(SettlementConfirmRequest request) {
        confirm(request,true);
    }

    private void confirm(SettlementConfirmRequest request, boolean channel) {
        if (request.getOrderId() == null) {
            throw new BusinessException(400, "交易单ID不能为空");
        }
        if (!StringUtils.hasText(request.getResult())) {
            throw new BusinessException(400, "交割结果不能为空");
        }

        String result = request.getResult().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("SUCCESS", "PARTIAL_SUCCESS", "FAILED").contains(result)) {
            throw new BusinessException(400, "交割结果只能为成功、部分成功或失败");
        }

        var context = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (context != null) context.setAttribute("settlementReport", "order=" + request.getOrderId() + " result=" + result, 0);
        // Match the error desk lock order. A replay of a completed attempt is still allowed.
        TradeOrder preflight = tradeOrderMapper.selectById(request.getOrderId());
        ErrorTradeRecord error = preflight != null && "ERROR_RETRY".equals(preflight.getOrderType())
                ? retries.lockSource(preflight) : null;
        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(request.getOrderId());
        if (order == null) {
            throw new BusinessException(404, "交易单不存在");
        }

        List<TradeOrderItem> items = tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, order.getId())
                .orderByAsc(TradeOrderItem::getId));
        if (CollectionUtils.isEmpty(items)) {
            throw new BusinessException(400, "交易单没有明细");
        }

        List<DeliveryOrder> existingDeliveries = deliveryOrderMapper.selectList(new LambdaQueryWrapper<DeliveryOrder>()
                .eq(DeliveryOrder::getOrderId, order.getId())
                .orderByAsc(DeliveryOrder::getId));
        boolean replay = isIdempotentResult(order, result, existingDeliveries);
        if (!channel && !replay) executionPricing.requireUnclaimed(order.getId());
        if (!replay && (!"SUBMITTED".equals(order.getStatus()) || existingDeliveries.stream()
                .anyMatch(delivery -> !"PENDING".equals(delivery.getResult())))) {
            throw new BusinessException(409, "只有已提交且全部待确认的交易单可交割，不能覆盖原回报");
        }
        // Historical submitted orders can lack the entire set. Never fill gaps in a broken set.
        List<DeliveryOrder> deliveries = existingDeliveries.isEmpty()
                ? createPendingDeliveryObjects(order, items) : existingDeliveries;
        var pricing = executionPricing.resolve(order, items, deliveries, replay);
        Map<Long, SettlementConfirmItemRequest> reports = SettlementReport.validate(order, items, deliveries, request, result, replay, pricing);
        executionPricing.recordConfirmation(order.getId(),request.getActualConfirmDate(),!"FAILED".equals(result),replay,channel);
        if (replay) return;
        if ("ERROR_RETRY".equals(order.getOrderType())) {
            if (error == null || !order.getId().equals(error.getRetryOrderId())
                    || !"RESUBMITTED".equals(error.getHandleStatus()) || !error.getId().equals(order.getErrorRecordId()))
                throw new BusinessException(409, "补单与在途差错不匹配");
            var evidence = RetryLedger.read(error, errorTradeRecordMapper);
            if (evidence.getBlockedReason() != null) throw new BusinessException(400, evidence.getBlockedReason());
            if (!evidence.isActive()) throw new BusinessException(409, "未找到有效在途补单");
        }
        if (request.getActualConfirmDate()!=null) {
            if (wealthAccountMapper.lockById(order.getWealthAccountId())==null)
                throw new BusinessException(404,"财富账户不存在");
            calendar.postingTime(order.getWealthAccountId(),request.getActualConfirmDate());
        }
        applySettlementResult(order, items, deliveries, reports);
        if (!pricing.isEmpty()) executionPricing.store(deliveries, pricing);
        if (error != null) retries.settled(error, order);
    }

    private List<DeliveryOrder> createPendingDeliveryObjects(TradeOrder order, List<TradeOrderItem> items) {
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
        return deliveries;
    }

    private void applySettlementResult(TradeOrder order, List<TradeOrderItem> items, List<DeliveryOrder> deliveries,
                                       Map<Long, SettlementConfirmItemRequest> itemResultMap) {
        Map<Long, TradeOrderItem> itemMap = items.stream()
                .collect(Collectors.toMap(TradeOrderItem::getId, Function.identity()));
        List<TradeOrderItem> settledItems = new ArrayList<>();
        List<SettlementPosting> settledPostings = new ArrayList<>();
        List<DeliveryOrder> failedDeliveries = new ArrayList<>();
        for (DeliveryOrder delivery : deliveries) {
            TradeOrderItem item = itemMap.get(delivery.getOrderItemId());
            SettlementConfirmItemRequest report = itemResultMap.get(item.getId());
            String result = report.getResult();
            delivery.setConfirmedAt(LocalDateTime.now());
            delivery.setResult(result);
            delivery.setErrorCode(report.getErrorCode());
            delivery.setErrorReason(report.getErrorReason());
            if ("FAILED".equals(result)) {
                delivery.setConfirmedAmount(BigDecimal.ZERO);
                delivery.setConfirmedShare(BigDecimal.ZERO);
            } else {
                BigDecimal amount = report.getConfirmedAmount();
                BigDecimal share = report.getConfirmedShare();
                if (share == null) {
                    share = amount.divide(getLatestNav(item.getFundId()), 6, RoundingMode.HALF_UP);
                }
                if (share.signum() <= 0) throw new BusinessException(400, "折算确认份额必须大于零");
                delivery.setConfirmedAmount(amount);
                delivery.setConfirmedShare(share);
                TradeOrderItem settled = settlementItem(item, amount, share);
                settledItems.add(settled);
                settledPostings.add(new SettlementPosting(delivery, settled));
            }
            if (!"SUCCESS".equals(result)) failedDeliveries.add(delivery);
            item.setStatus(switch (result) {
                case "SUCCESS" -> "CONFIRMED";
                case "PARTIAL_SUCCESS" -> "PARTIAL_CONFIRMED";
                default -> "FAILED";
            });
        }
        if (order.getClientAmount() != null && items.stream().map(TradeOrderItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(order.getClientAmount()) != 0) {
            throw new BusinessException(409, "明细金额合计与原申请不一致");
        }
        for (DeliveryOrder delivery : deliveries) {
            int written = delivery.getId() == null ? deliveryOrderMapper.insert(delivery) : deliveryOrderMapper.updateById(delivery);
            if (written != 1) throw new BusinessException(409, "交割记录未能保存");
        }
        for (TradeOrderItem item : items) {
            if (tradeOrderItemMapper.updateById(item) != 1) throw new BusinessException(409, "交易明细更新失败");
        }

        BigDecimal filledBasis = BigDecimal.ZERO;
        if (order.getClientShares() != null && "REDEEM".equals(order.getOrderType())) {
            for (TradeOrderItem item : items) {
                var row = itemResultMap.get(item.getId());
                if ("SUCCESS".equals(row.getResult())) filledBasis = filledBasis.add(item.getAmount());
                else if ("PARTIAL_SUCCESS".equals(row.getResult())) filledBasis = filledBasis.add(
                    item.getShareAmount() == null || item.getShareAmount().signum() == 0 ? row.getConfirmedAmount()
                    : item.getAmount().multiply(row.getConfirmedShare()).divide(item.getShareAmount(), 12, RoundingMode.HALF_UP));
            }
            order.setConfirmedProductShares(order.getClientShares().multiply(filledBasis)
                    .divide(order.getClientAmount(), 6, RoundingMode.HALF_UP));
        }
        postSettlement(order, settledPostings);
        // A partially filled ER returns to the same ET. Never create a second spendable error.
        if (!"ERROR_RETRY".equals(order.getOrderType())) createFailedErrorTasks(order, failedDeliveries);

        if (failedDeliveries.isEmpty()) {
            order.setStatus("CONFIRMED");
        } else if (settledItems.isEmpty()) {
            order.setStatus("FAILED");
        } else {
            order.setStatus("PARTIAL_CONFIRMED");
        }
        if (tradeOrderMapper.updateById(order) != 1) throw new BusinessException(409, "交易单更新失败");
        createSettlementMessage(order, settledItems.size(), items.size());
        parentStatusAggregator.refreshForOrder(order);
    }

    private TradeOrderItem settlementItem(TradeOrderItem source, BigDecimal amount, BigDecimal share) {
        TradeOrderItem item = new TradeOrderItem();
        item.setId(source.getId());
        item.setOrderId(source.getOrderId());
        item.setFundId(source.getFundId());
        item.setDirection(source.getDirection());
        item.setAmount(amount);
        item.setShareAmount(share);
        item.setStatus(source.getStatus());
        return item;
    }

    private void postSettlement(TradeOrder order, List<SettlementPosting> postings) {
        boolean purchase = "CLIENT_PURCHASE".equals(order.getSourceType()) && "BUY".equals(order.getOrderType());
        boolean redemption = "CLIENT_REDEMPTION".equals(order.getSourceType()) && "REDEEM".equals(order.getOrderType());
        boolean retry = "ERROR_RETRY".equals(order.getOrderType());
        if (postings.isEmpty() && !purchase && !retry && !funding.hasReserve(order.getId())) {
            if (redemption) order.setConfirmedProductShares(BigDecimal.ZERO);
            return;
        }
        WealthAccount account = wealthAccountMapper.lockById(order.getWealthAccountId());
        if (account == null) throw new BusinessException(404, "财富账户不存在");
        if (!order.getProductId().equals(account.getProductId())) throw new BusinessException(409, "账户与交易产品不符");
        funding.release(order, account);
        // A sell cannot borrow shares from a buy in this same report. Serialize all orders on this account.
        postings.sort(java.util.Comparator.comparing(p -> isBuy(p.item())));
        updatePositionsByDirection(order, account, postings);
        boolean clientRetry = retry && retryClients.post(order, account, postings.isEmpty() ? null : postings.get(0).delivery());
        if (purchase || redemption) {
            BigDecimal total = postings.stream().map(p -> p.item().getAmount()).reduce(BigDecimal.ZERO, BigDecimal::add);
            settleClientOrder(order, postings, account, purchase, total);
        } else if (!clientRetry) {
            settleOperationOrder(order, postings, account);
        }
        if (account.getAvailableCash().signum() < 0 || account.getTotalAsset().signum() < 0)
            throw new BusinessException(409, "账户资金不足，整单未入账");
        if (wealthAccountMapper.updateById(account) != 1) throw new BusinessException(409, "账户入账失败");
        if (!postings.isEmpty()) accountLedgerService.createIncomeDetail(account.getId(), order.getProductId(), null,
                BigDecimal.ZERO, "SETTLEMENT_INCOME");
        accountLedgerService.createAssetSnapshot(account.getId());
    }

    private boolean isBuy(TradeOrderItem item) {
        return Set.of("BUY", "SUBSCRIBE").contains(item.getDirection());
    }

    private void settleOperationOrder(TradeOrder order, List<SettlementPosting> postings, WealthAccount account) {
        // Select the transaction rate per direction. Annual advice fees are accrued separately.
        BigDecimal cash = defaultZero(account.getAvailableCash());
        BigDecimal charged = BigDecimal.ZERO;
        boolean prepaid = "BUY".equals(order.getOrderType());
        for (SettlementPosting posting : postings) {
            TradeOrderItem item = posting.item();
            BigDecimal amount = item.getAmount();
            BigDecimal delta = isBuy(item) ? amount.negate() : amount;
            if (prepaid) {
                if (defaultZero(account.getFrozenAmount()).compareTo(amount) < 0)
                    throw new BusinessException(409, "冻结本金不足，整单未入账");
                account.setFrozenAmount(account.getFrozenAmount().subtract(amount));
                delta = BigDecimal.ZERO;
            }
            String type = settlementFlowType(item);
            LedgerTraceContext trace = LedgerTraceContext.forDelivery(order, posting.delivery(), type);
            accountLedgerService.createTransactionFlow(trace, account.getId(), account.getCustomerId(), order.getProductId(),
                    type, delta, cash, cash.add(delta), prepaid ? "冻结本金转入持仓，不再扣款" : "交易交割确认");
            cash = cash.add(delta);
            BigDecimal rate = getFeeRate(order.getProductId(), item.getDirection());
            boolean legacy = "BUY".equals(order.getOrderType()) || "REDEEM".equals(order.getOrderType());
            BigDecimal fee = amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            String note = "按实际确认金额计费";
            if (legacy) fee = fee.setScale(6);
            else {
                var quote = fundCharges.settle(order,posting.delivery(),rate);
                rate = quote.rate(); fee = quote.fee(); note = quote.note();
            }
            if (fee.signum() > 0) {
                LedgerTraceContext feeTrace = LedgerTraceContext.forDelivery(order, posting.delivery(), "FEE");
                TransactionFlow debit = accountLedgerService.createTransactionFlow(feeTrace, account.getId(),
                        account.getCustomerId(), order.getProductId(), "FEE", fee.negate(), cash, cash.subtract(fee), "交易费用扣收");
                if (legacy) accountLedgerService.createFeeDetail(feeTrace, account.getId(), order.getProductId(), debit.getId(),
                        fee, rate, "TRANSACTION_FEE", "交易交割费用");
                else accountLedgerService.recordClientFee(feeTrace, account.getId(), order.getProductId(), debit.getId(),
                        amount, fee, rate, isBuy(item) ? "SUBSCRIPTION_FEE" : "REDEMPTION_FEE",
                        (isBuy(item) ? "调仓买入，" : "调仓卖出，") + note);
                cash = cash.subtract(fee);
            }
            if (!isBuy(item)) cash = funding.defer(order, posting.delivery(), account, cash, fee);
            charged = charged.add(fee);
            if (cash.signum() < 0) throw new BusinessException(409, "账户可用资金不足，整单未入账");
        }
        account.setAvailableCash(cash);
        account.setTotalAsset(defaultZero(account.getTotalAsset()).subtract(charged));
    }

    // A purchase already debited available cash and fee at acceptance. A redemption only credits
    // confirmed proceeds, with cent rounding on the order total rather than on individual funds.
    private void settleClientOrder(TradeOrder order, List<SettlementPosting> postings, WealthAccount account,
                                   boolean purchase, BigDecimal total) {
        BigDecimal cash = defaultZero(account.getAvailableCash());
        BigDecimal rate = order.getClientFeeRate() == null ? getFeeRate(order.getProductId(), order.getOrderType())
                : order.getClientFeeRate();
        if (!purchase && fundCharges.configured(order.getProductId(),"SELL")) rate=getFeeRate(order.getProductId(),"SELL");
        if (purchase) {
            // Even legacy orders must have a matching application debit. Never charge blindly on settlement.
            BigDecimal expected = order.getClientFee() != null ? order.getClientFee()
                    : total.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            if (tradeOrderMapper.collectedPurchaseFee(order.getId(), account.getId()).compareTo(expected) != 0)
                throw new BusinessException(409, "原申购费与扣款流水不符，请先核对原申请");
            BigDecimal reserved = tradeOrderMapper.reservedPrincipal(order.getId(), account.getId());
            if (reserved.compareTo(order.getClientAmount() == null ? total : order.getClientAmount()) != 0)
                throw new BusinessException(409, "申购本金与本单冻结流水不符，请核对原申请");
            if (order.getClientAmount() != null && total.compareTo(order.getClientAmount()) < 0) {
                accountLedgerService.releaseUnfilledPurchase(order, account, total);
                cash = account.getAvailableCash();
            } else {
                if (defaultZero(account.getFrozenAmount()).compareTo(total) < 0)
                    throw new BusinessException(409, "申购冻结本金不足，未入账");
                account.setFrozenAmount(account.getFrozenAmount().subtract(total));
            }
        }
        BigDecimal cumulative = BigDecimal.ZERO;
        BigDecimal charged = BigDecimal.ZERO;
        for (SettlementPosting posting : postings) {
            TradeOrderItem item = posting.item();
            String type = settlementFlowType(item);
            BigDecimal change = purchase ? BigDecimal.ZERO : item.getAmount();
            LedgerTraceContext trace = LedgerTraceContext.forDelivery(order, posting.delivery(), type);
            accountLedgerService.createTransactionFlow(trace, account.getId(), account.getCustomerId(), order.getProductId(),
                    type, change, cash, cash.add(change), purchase ? "冻结本金转入持仓，不再扣款" : "赎回交割入账（扣费前）");
            cash = cash.add(change);
            if (purchase) {
                fundCharges.settle(order,posting.delivery(),rate);
                continue;
            }
            cumulative = cumulative.add(change);
            BigDecimal totalFee = cumulative.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal fee = totalFee.subtract(charged);
            BigDecimal legRate = rate;
            String note = "按累计成交金额分摊赎回费";
            if (fundCharges.configured(order.getProductId(),"SELL")) {
                var quote = fundCharges.settle(order,posting.delivery(),rate);
                legRate = quote.rate(); fee = quote.fee(); note = quote.note();
                totalFee = charged.add(fee);
            }
            if (fee.signum() > 0) {
                LedgerTraceContext feeTrace = LedgerTraceContext.forDelivery(order, posting.delivery(), "FEE");
                TransactionFlow debit = accountLedgerService.createTransactionFlow(feeTrace, account.getId(), account.getCustomerId(),
                        order.getProductId(), "FEE", fee.negate(), cash, cash.subtract(fee), "赎回费扣收");
                accountLedgerService.recordClientFee(feeTrace, account.getId(), order.getProductId(), debit.getId(),
                        change, fee, legRate, "REDEMPTION_FEE", note);
                cash = cash.subtract(fee);
            }
            cash = funding.defer(order, posting.delivery(), account, cash, fee);
            charged = totalFee;
        }
        account.setAvailableCash(cash);
        account.setTotalAsset(defaultZero(account.getTotalAsset()).subtract(charged));

    }

    private void updatePositionsByDirection(TradeOrder order, WealthAccount account, List<SettlementPosting> postings) {
        Long accountId = account.getId();
        for (SettlementPosting posting : postings) {
            TradeOrderItem item = posting.item();
            String direction = String.valueOf(item.getDirection()).toUpperCase(Locale.ROOT);
            if ("BUY".equals(direction) || "SUBSCRIBE".equals(direction)) {
                upsertBuyPosition(order, posting.delivery(), accountId, item);
            } else if ("SELL".equals(direction) || "REDEEM".equals(direction)) {
                BigDecimal realized = reduceSellPosition(order, posting.delivery(), accountId, item);
                account.setTotalAsset(defaultZero(account.getTotalAsset()).add(realized));
            }
        }
    }

    private void upsertBuyPosition(TradeOrder order, DeliveryOrder delivery, Long accountId, TradeOrderItem item) {
        AccountPosition position = getPosition(accountId, item.getFundId());
        BigDecimal share = resolveShareByDirection(item);
        BigDecimal amount = defaultZero(item.getAmount());
        BigDecimal beforeShare = position == null ? BigDecimal.ZERO : defaultZero(position.getShareAmount());
        BigDecimal beforeCost = position == null ? BigDecimal.ZERO : defaultZero(position.getCostAmount());
        if (position == null) {
            position = new AccountPosition();
            position.setWealthAccountId(accountId);
            position.setFundId(item.getFundId());
            position.setShareAmount(share);
            position.setMarketValue(amount);
            position.setCostAmount(amount);
            if (accountPositionMapper.insert(position) != 1) throw new BusinessException(409, "持仓创建失败");
            insertPositionChangeLog(order, delivery, accountId, item.getFundId(), changeType(order, item.getDirection()),
                    beforeShare, share, position.getShareAmount(), amount, beforeCost, amount,
                    position.getCostAmount(), "买入交割增加持仓");
            return;
        }
        position.setShareAmount(defaultZero(position.getShareAmount()).add(share));
        position.setMarketValue(defaultZero(position.getMarketValue()).add(amount));
        position.setCostAmount(defaultZero(position.getCostAmount()).add(amount));
        if (accountPositionMapper.updateById(position) != 1) throw new BusinessException(409, "持仓更新失败");
        insertPositionChangeLog(order, delivery, accountId, item.getFundId(), changeType(order, item.getDirection()),
                beforeShare, share, position.getShareAmount(), amount, beforeCost, amount,
                position.getCostAmount(), "买入交割增加持仓");
    }

    private BigDecimal reduceSellPosition(TradeOrder order, DeliveryOrder delivery, Long accountId, TradeOrderItem item) {
        AccountPosition position = getPosition(accountId, item.getFundId());
        if (position == null) {
            throw new BusinessException(400, "赎回基金持仓不存在");
        }
        BigDecimal requestedShare = resolveShareByDirection(item);
        if (defaultZero(position.getShareAmount()).compareTo(requestedShare) < 0) {
            throw new BusinessException(400, "赎回份额超过当前持仓份额");
        }
        BigDecimal share = requestedShare;
        BigDecimal amount = defaultZero(item.getAmount());
        BigDecimal beforeShare = defaultZero(position.getShareAmount());
        BigDecimal beforeCost = defaultZero(position.getCostAmount());
        position.setShareAmount(beforeShare.subtract(share));
        BigDecimal releasedValue = defaultZero(position.getMarketValue()).multiply(share)
                .divide(beforeShare, 6, RoundingMode.HALF_UP);
        // 客户按组合赎回。若差异只来自基金份额的六位舍入，按已确认金额释放市值及对应成本。
        // 对整笔清仓、真实价差及调仓卖出仍按实际份额比例释放。
        BigDecimal beforeValue = defaultZero(position.getMarketValue());
        BigDecimal costReleased = beforeCost.multiply(share).divide(beforeShare, 6, RoundingMode.HALF_UP);
        if ("CLIENT_REDEMPTION".equals(order.getSourceType()) && beforeValue.signum()>0
                && share.compareTo(beforeShare)<0 && amount.compareTo(beforeValue)<0) {
            // |成交额 / 持仓单价 - 已确认份额| <= 0.0000005 份。交叉相乘避免二次取整。
            BigDecimal delta = amount.multiply(beforeShare).subtract(share.multiply(beforeValue)).abs();
            if (delta.compareTo(beforeValue.multiply(new BigDecimal("0.0000005"))) <= 0) {
                releasedValue = amount;
                costReleased = beforeCost.multiply(amount).divide(beforeValue,6,RoundingMode.HALF_UP);
            }
        }
        position.setMarketValue(beforeValue.subtract(releasedValue));
        position.setCostAmount(beforeCost.subtract(costReleased));
        if (accountPositionMapper.updateById(position) != 1) throw new BusinessException(409, "持仓更新失败");
        insertPositionChangeLog(order, delivery, accountId, item.getFundId(), changeType(order, item.getDirection()),
                beforeShare, share.negate(), position.getShareAmount(), amount.negate(), beforeCost,
                costReleased.negate(), position.getCostAmount(), "赎回交割减少持仓");
        return amount.subtract(releasedValue);
    }

    private void insertPositionChangeLog(TradeOrder order, DeliveryOrder delivery, Long accountId, Long fundId,
                                         String changeType, BigDecimal beforeQuantity, BigDecimal changeQuantity,
                                         BigDecimal afterQuantity, BigDecimal changeAmount,
                                         BigDecimal beforeCostAmount, BigDecimal costChangeAmount,
                                         BigDecimal afterCostAmount, String remark) {
        if (delivery == null || delivery.getId() == null) {
            throw new BusinessException(400, "持仓变更日志缺少交割单关联");
        }
        PositionChangeLog log = new PositionChangeLog();
        log.setWealthAccountId(accountId);
        log.setFundId(fundId);
        log.setTradeOrderId(order.getId());
        log.setDeliveryOrderId(delivery.getId());
        LedgerTraceContext traceContext = LedgerTraceContext.forDelivery(order, delivery, changeType);
        log.setBusinessKey(traceContext.businessKey());
        log.setSourceType(traceContext.sourceType());
        log.setSourceId(traceContext.sourceId());
        log.setChangeType(changeType);
        log.setBeforeQuantity(defaultZero(beforeQuantity));
        log.setChangeQuantity(defaultZero(changeQuantity));
        log.setAfterQuantity(defaultZero(afterQuantity));
        log.setUnitNav(unitNav(changeAmount, changeQuantity));
        log.setChangeAmount(defaultZero(changeAmount));
        log.setBeforeCostAmount(defaultZero(beforeCostAmount));
        log.setCostChangeAmount(defaultZero(costChangeAmount));
        log.setAfterCostAmount(defaultZero(afterCostAmount));
        log.setIsReversal(false);
        log.setRemark(remark);
        var actor = com.example.advisor.auth.service.impl.WorkspaceAccess.operator();
        log.setCreatedBy(actor == null ? "SYSTEM" : actor.name());
        if (positionChangeLogMapper.insert(log) != 1) {
            throw new BusinessException(500, "持仓变更日志生成失败");
        }
    }

    private BigDecimal resolveShareByDirection(TradeOrderItem item) {
        if (item.getShareAmount() != null && item.getShareAmount().compareTo(BigDecimal.ZERO) > 0) {
            return item.getShareAmount();
        }
        return defaultZero(item.getAmount()).divide(getLatestNav(item.getFundId()), 6, RoundingMode.HALF_UP);
    }

    private String settlementFlowType(TradeOrderItem item) {
        String direction = String.valueOf(item.getDirection()).toUpperCase(Locale.ROOT);
        if ("BUY".equals(direction) || "SUBSCRIBE".equals(direction)) {
            return "BUY_CONFIRM";
        }
        if ("SELL".equals(direction) || "REDEEM".equals(direction)) {
            return "REDEEM_CONFIRM";
        }
        return "SETTLEMENT";
    }

    private String changeType(TradeOrder order, String direction) {
        String orderType = String.valueOf(order.getOrderType()).toUpperCase(Locale.ROOT);
        String value = String.valueOf(direction).toUpperCase(Locale.ROOT);
        if ("ERROR_RETRY".equals(orderType)) {
            return "ERROR_RETRY";
        }
        if ("REBALANCE".equals(orderType) || "ACCOUNT_REBALANCE".equals(orderType)) {
            return ("BUY".equals(value) || "SUBSCRIBE".equals(value)) ? "REBALANCE_BUY" : "REBALANCE_REDEEM";
        }
        return ("BUY".equals(value) || "SUBSCRIBE".equals(value)) ? "BUY_SETTLEMENT" : "REDEEM_SETTLEMENT";
    }

    private BigDecimal unitNav(BigDecimal amount, BigDecimal share) {
        BigDecimal absShare = defaultZero(share).abs();
        if (absShare.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return defaultZero(amount).abs().divide(absShare, 6, RoundingMode.HALF_UP);
    }

    private void createFailedErrorTasks(TradeOrder order, List<DeliveryOrder> failedDeliveries) {
        if (CollectionUtils.isEmpty(failedDeliveries)) {
            return;
        }
        long existingErrorCount = countErrorNo();
        for (DeliveryOrder delivery : failedDeliveries) {
            Long count = errorHandlingTaskMapper.selectCount(new LambdaQueryWrapper<ErrorHandlingTask>()
                    .eq(ErrorHandlingTask::getDeliveryOrderId, delivery.getId()));
            if (count == null || count == 0) {
                ErrorHandlingTask errorTask = new ErrorHandlingTask();
                errorTask.setErrorTaskNo(BusinessNoGenerator.next("ET", existingErrorCount++));
                errorTask.setDeliveryOrderId(delivery.getId());
                errorTask.setOriginalOrderId(order.getId());
                errorTask.setOriginalOrderItemId(delivery.getOrderItemId());
                errorTask.setWealthAccountId(order.getWealthAccountId());
                errorTask.setOriginalFundId(delivery.getFundId());
                errorTask.setStatus("PENDING");
                errorTask.setErrorReason(delivery.getErrorReason());
                errorHandlingTaskMapper.insert(errorTask);
            }
            errorHandlingService.createRecordForFailedSettlement(order, delivery);
        }
    }

    private void createSettlementMessage(TradeOrder order, int successCount, int totalCount) {
        WealthAccount account = wealthAccountMapper.selectById(order.getWealthAccountId());
        if (account == null || account.getCustomerId() == null) {
            return;
        }
        String status = String.valueOf(order.getStatus()).toUpperCase(Locale.ROOT);
        String messageKey = "TRADE-SETTLEMENT-" + order.getId() + "-" + status;
        Long existing = clientMessageMapper.selectCount(new LambdaQueryWrapper<ClientMessage>()
                .eq(ClientMessage::getMessageKey, messageKey));
        if (existing != null && existing > 0) {
            return;
        }

        ClientMessage message = new ClientMessage();
        message.setCustomerId(account.getCustomerId());
        message.setMessageKey(messageKey);
        message.setCategory(java.util.Set.of("REBALANCE","ACCOUNT_REBALANCE").contains(order.getOrderType()) ? "REBALANCE" : "TRADE");
        message.setPriority("FAILED".equals(status) ? "HIGH" : "MEDIUM");
        message.setActionText("查看委托");
        message.setActionPath("/client/orders/" + order.getId());
        message.setRelatedType("ORDER");
        message.setRelatedId(order.getId());
        message.setReadStatus("UNREAD");
        message.setCreateTime(LocalDateTime.now());
        message.setUpdateTime(LocalDateTime.now());

        if ("FAILED".equals(status)) {
            message.setTitle("委托处理异常");
            message.setSummary("本次委托存在未成功确认的交易，请查看委托详情。");
            message.setContent("本次委托未完成交割确认，系统已记录异常并进入后续处理流程。");
        } else if ("PARTIAL_CONFIRMED".equals(status)) {
            message.setTitle("委托部分确认");
            message.setSummary("本次委托部分成交，未成交部分已登记差错。");
            message.setContent("本次委托有成交的明细为 " + successCount + "/" + totalCount + " 笔基金交易，可在委托详情中查看交割结果。");
        } else {
            String typeLabel = switch (String.valueOf(order.getOrderType()).toUpperCase(Locale.ROOT)) {
                case "BUY" -> "买入";
                case "REDEEM" -> "赎回";
                case "REBALANCE" -> "组合调仓";
                case "ACCOUNT_REBALANCE" -> "账户调仓";
                default -> "交易";
            };
            message.setTitle(typeLabel + "委托已确认");
            message.setSummary("您的" + typeLabel + "委托已完成确认，可在委托详情中查看。");
            message.setContent("系统已完成本次" + typeLabel + "委托的交易单和交割单确认，并同步更新持仓、资产、费用和资金流水。");
        }
        if (funding.hasReceivable(order.getId())) {
            message.setSummary("成交已确认，卖出款仍在途。请在委托详情核对实际到账进度。");
            message.setContent(message.getContent()+" 卖出净额按到账凭证分批转入可用资金。");
        }
        clientMessageMapper.insert(message);
    }

    private AccountPosition getPosition(Long accountId, Long fundId) {
        return accountPositionMapper.selectOne(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId, accountId)
                .eq(AccountPosition::getFundId, fundId)
                .last("LIMIT 1"));
    }

    private BigDecimal getLatestNav(Long fundId) {
        Fund fund = fundMapper.selectById(fundId);
        if (fund != null && fund.getLatestNav() != null && fund.getLatestNav().compareTo(BigDecimal.ZERO) > 0) {
            return fund.getLatestNav();
        }
        FundNav latestNav = fundNavMapper.selectOne(new LambdaQueryWrapper<FundNav>()
                .eq(FundNav::getFundId, fundId)
                .gt(FundNav::getNav, BigDecimal.ZERO)
                .orderByDesc(FundNav::getNavDate)
                .orderByDesc(FundNav::getId)
                .last("LIMIT 1"));
        if (latestNav != null && latestNav.getNav() != null && latestNav.getNav().compareTo(BigDecimal.ZERO) > 0) {
            return latestNav.getNav();
        }
        throw new BusinessException(400, "基金缺少最新净值，无法交割: " + fundId);
    }

    private BigDecimal getFeeRate(Long productId, String orderType) {
        return TradeFeeRates.resolve(portfolioProductRuleMapper, productId, orderType);
    }

    private boolean isIdempotentResult(TradeOrder order, String result, List<DeliveryOrder> existingDeliveries) {
        if (CollectionUtils.isEmpty(existingDeliveries)) {
            return false;
        }
        boolean allSuccess = existingDeliveries.stream().allMatch(delivery -> "SUCCESS".equals(delivery.getResult()));
        boolean allFailed = existingDeliveries.stream().allMatch(delivery -> "FAILED".equals(delivery.getResult()));
        boolean partial = existingDeliveries.stream().anyMatch(delivery -> "PARTIAL_SUCCESS".equals(delivery.getResult()))
                || (existingDeliveries.stream().anyMatch(delivery -> "SUCCESS".equals(delivery.getResult()))
                && existingDeliveries.stream().anyMatch(delivery -> "FAILED".equals(delivery.getResult())));
        return ("SUCCESS".equals(result) && allSuccess && "CONFIRMED".equals(order.getStatus()))
                || ("FAILED".equals(result) && allFailed && "FAILED".equals(order.getStatus()))
                || ("PARTIAL_SUCCESS".equals(result) && partial && "PARTIAL_CONFIRMED".equals(order.getStatus()));
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private long countErrorNo() {
        String dayPrefix = "ET" + LocalDate.now().format(DAY_FORMATTER);
        ErrorHandlingTask latestLegacy = errorHandlingTaskMapper.selectOne(new LambdaQueryWrapper<ErrorHandlingTask>()
                .likeRight(ErrorHandlingTask::getErrorTaskNo, dayPrefix)
                .orderByDesc(ErrorHandlingTask::getErrorTaskNo)
                .last("LIMIT 1"));
        ErrorTradeRecord latestRecord = errorTradeRecordMapper.selectOne(new LambdaQueryWrapper<ErrorTradeRecord>()
                .likeRight(ErrorTradeRecord::getErrorNo, dayPrefix)
                .orderByDesc(ErrorTradeRecord::getErrorNo)
                .last("LIMIT 1"));
        return Math.max(
                maxSuffix(latestLegacy == null ? null : latestLegacy.getErrorTaskNo(), dayPrefix),
                maxSuffix(latestRecord == null ? null : latestRecord.getErrorNo(), dayPrefix));
    }

    private long maxSuffix(String businessNo, String dayPrefix) {
        if (!StringUtils.hasText(businessNo) || !businessNo.startsWith(dayPrefix)) {
            return 0;
        }
        try {
            return Long.parseLong(businessNo.substring(dayPrefix.length()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private record SettlementPosting(DeliveryOrder delivery, TradeOrderItem item) {
    }
}
