package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.IncomeDetail;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.IncomeDetailMapper;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.support.BusinessNoAllocator;
import com.example.advisor.trade.support.LedgerTraceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AccountLedgerServiceImpl implements AccountLedgerService {

    private final BusinessNoAllocator businessNoAllocator;

    private final WealthAccountMapper wealthAccountMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final WealthAccountAssetMapper wealthAccountAssetMapper;
    private final IncomeDetailMapper incomeDetailMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final TransactionFlowMapper transactionFlowMapper;
    private final FundCharges fundCharges;
    private final TradeCalendar calendar;

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor=Exception.class)
    public void createAssetSnapshot(Long accountId) {
        WealthAccount account = wealthAccountMapper.lockById(accountId);
        if (account == null) {
            throw new BusinessException(404, "财富账户不存在");
        }
        List<AccountPosition> positions = accountPositionMapper.selectList(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId, accountId));
        BigDecimal marketValue = positions.stream()
                .map(position -> defaultZero(position.getMarketValue()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        

        LocalDate assetDate = calendar.postingTime(accountId).toLocalDate();
        WealthAccountAsset snapshot = wealthAccountAssetMapper.selectOne(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, accountId)
                .eq(WealthAccountAsset::getAssetDate, assetDate).last("FOR UPDATE"));
        WealthAccountAsset previousSnapshot = wealthAccountAssetMapper.selectOne(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, accountId)
                .lt(WealthAccountAsset::getAssetDate, assetDate)
                .orderByDesc(WealthAccountAsset::getAssetDate)
                .orderByDesc(WealthAccountAsset::getId)
                .last("LIMIT 1 FOR UPDATE"));
        if (snapshot == null) {
            snapshot = new WealthAccountAsset();
            snapshot.setAccountId(accountId);
            snapshot.setAssetDate(assetDate);
        }
        BigDecimal totalAsset = defaultZero(account.getTotalAsset());
        snapshot.setTotalAsset(totalAsset);
        snapshot.setAvailableAmount(defaultZero(account.getAvailableCash()));
        snapshot.setFrozenAmount(defaultZero(account.getFrozenAmount()));
        snapshot.setMarketValue(marketValue);
        // Exclude external transfers when comparing balances. Trades, fee refunds and holds are internal changes.
        BigDecimal netIn = transactionFlowMapper.selectList(new LambdaQueryWrapper<TransactionFlow>()
                .eq(TransactionFlow::getAccountId, accountId).eq(TransactionFlow::getStatus,"SUCCESS")
                .in(TransactionFlow::getFlowType,"TRANSFER_IN","TRANSFER_OUT","OPEN_ACCOUNT")
                .ge(TransactionFlow::getFlowTime,assetDate.atStartOfDay())
                .lt(TransactionFlow::getFlowTime,assetDate.plusDays(1).atStartOfDay()))
                .stream().map(f -> "TRANSFER_OUT".equals(f.getFlowType())
                        ? defaultZero(f.getAmount()).abs().negate() : defaultZero(f.getAmount()))
                .reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal daily = previousSnapshot == null && netIn.signum()==0
                ? positionIncome(positions)
                : totalAsset.subtract(netIn).subtract(previousSnapshot==null?BigDecimal.ZERO:defaultZero(previousSnapshot.getTotalAsset()));
        snapshot.setDailyIncome(daily);
        snapshot.setAccumulatedIncome(daily.add(previousSnapshot==null?BigDecimal.ZERO:defaultZero(previousSnapshot.getAccumulatedIncome())));
        int written = snapshot.getId() == null ? wealthAccountAssetMapper.insert(snapshot) : wealthAccountAssetMapper.updateById(snapshot);
        if (written != 1) throw new BusinessException(409, "账户快照保存失败");
    }

    @Override
    public void createIncomeDetail(Long accountId, Long productId, Long fundId, BigDecimal incomeAmount, String incomeType) {
        IncomeDetail detail = new IncomeDetail();
        detail.setAccountId(accountId);
        detail.setProductId(productId);
        detail.setFundId(fundId);
        detail.setIncomeDate(calendar.postingTime(accountId).toLocalDate());
        detail.setIncomeType(StringUtils.hasText(incomeType) ? incomeType : "SETTLEMENT");
        detail.setIncomeAmount(defaultZero(incomeAmount));
        detail.setAccumulatedIncome(defaultZero(incomeAmount));
        incomeDetailMapper.insert(detail);
    }

    @Override
    public void createFeeDetail(Long accountId, Long productId, BigDecimal feeAmount, BigDecimal feeRate, String feeType, String remark) {
        createFeeDetail(accountId, productId, null, null, null, feeAmount, feeRate, feeType, remark);
    }

    @Override
    public void createFeeDetail(Long accountId, Long productId, Long orderId, Long tradeOrderId, Long settlementId,
                                BigDecimal feeAmount, BigDecimal feeRate, String feeType, String remark) {
        if (defaultZero(feeAmount).compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        WealthAccount account = wealthAccountMapper.selectById(accountId);
        FeeDetail detail = new FeeDetail();
        detail.setFeeNo(businessNoAllocator.nextLedgerNo("FEE"));
        detail.setCustomerId(account == null ? null : account.getCustomerId());
        detail.setAccountId(accountId);
        detail.setProductId(productId);
        detail.setOrderId(orderId);
        detail.setTradeOrderId(tradeOrderId);
        detail.setSettlementId(settlementId);
        detail.setFeeType(StringUtils.hasText(feeType) ? feeType : "SERVICE_FEE");
        detail.setFeeAmount(defaultZero(feeAmount));
        detail.setFeeDate(calendar.postingTime(accountId).toLocalDate());
        detail.setFeeRate(feeRate);
        detail.setCalculationBase(feeRate != null && feeRate.compareTo(BigDecimal.ZERO) > 0
                ? defaultZero(feeAmount).divide(feeRate, 6, java.math.RoundingMode.HALF_UP)
                : defaultZero(feeAmount));
        detail.setFeeDescription(remark);
        detail.setChargeDate(calendar.postingTime(accountId).toLocalDate());
        detail.setStatus("CHARGED");
        detail.setCreateTime(LocalDateTime.now());
        detail.setRemark(remark);
        feeDetailMapper.insert(detail);
    }

    @Override
    public FeeDetail createFeeDetail(LedgerTraceContext traceContext, Long accountId, Long productId, Long transactionFlowId,
                                     BigDecimal feeAmount, BigDecimal feeRate, String feeType, String remark) {
        if (defaultZero(feeAmount).compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        requireTraceContext(traceContext, true);
        BigDecimal base = defaultZero(feeRate).signum() > 0 ? feeAmount.divide(feeRate, 6, java.math.RoundingMode.HALF_UP) : feeAmount;
        return saveFee(traceContext, accountId, productId, transactionFlowId, base, feeAmount, feeRate, feeType, remark);
    }

    @Override
    public FeeDetail recordClientFee(LedgerTraceContext trace, Long accountId, Long productId, Long transactionFlowId,
                                      BigDecimal base, BigDecimal amount, BigDecimal rate, String type, String remark) {
        boolean refund = "SUBSCRIPTION_REFUND".equals(type);
        requireTraceContext(trace, "REDEMPTION_FEE".equals(type));
        if (transactionFlowId == null || base == null || base.signum() <= 0 || (refund
                ? trace.reversalOfFeeId() == null || amount.signum() >= 0
                : amount.signum() <= 0 || !("SUBSCRIPTION_FEE".equals(type) || "REDEMPTION_FEE".equals(type)
                    || ("ADVISORY_FEE".equals(type) && "ADVISORY_BILL".equals(trace.sourceType()))))) {
            throw new BusinessException(400, "客户交易费用缺少有效的计费依据或流水");
        }
        return saveFee(trace, accountId, productId, transactionFlowId, base, amount, rate, type, remark);
    }

    @Override
    public void releaseCancelledPurchase(TradeOrder order) {
        WealthAccount account = wealthAccountMapper.lockById(order.getWealthAccountId());
        releaseUnfilledPurchase(order, account, BigDecimal.ZERO);
        if (wealthAccountMapper.updateById(account) != 1) throw new BusinessException(409, "撤销申购更新账户失败");
        createAssetSnapshot(account.getId());
    }

    // Caller owns the order/account locks; consume the whole reservation, not just the filled part.
    @Override
    public void releaseUnfilledPurchase(TradeOrder order, WealthAccount account, BigDecimal filled) {
        BigDecimal principal = order.getClientAmount();
        BigDecimal paid = order.getClientFee();
        if (account == null || principal == null || paid == null || order.getClientFeeRate() == null
                || filled.signum() < 0 || filled.compareTo(principal) >= 0
                || defaultZero(account.getFrozenAmount()).compareTo(principal) < 0) {
            throw new BusinessException(409, "请先核对原申购的冻结本金与费用凭证");
        }
        BigDecimal unfilled = principal.subtract(filled);
        BigDecimal refundAmount = paid.subtract(fundCharges.retained(order,filled));
        TransactionFlow frozen = findFlowByIdempotencyKey(LedgerTraceContext.forOrder(order, "BUY_FREEZE").idempotencyKey());
        if (frozen == null || !account.getId().equals(frozen.getAccountId()) || refundAmount.signum() < 0
                || principal.negate().compareTo(frozen.getAmount()) != 0) throw new BusinessException(409, "原冻结流水或申购费不匹配");
        BigDecimal before = account.getAvailableCash();
        BigDecimal released = before.add(unfilled);
        createTransactionFlow(LedgerTraceContext.forOrder(order, "BUY_RELEASE").withReversalOfFlow(frozen.getId()),
                account.getId(), account.getCustomerId(), order.getProductId(), "BUY_RELEASE", unfilled, before, released, "释放未成交申购本金");
        if (refundAmount.signum() > 0) {
            FeeDetail debit = findFeeByIdempotencyKey(LedgerTraceContext.forOrder(order, "FEE_DEDUCT").forFee("SUBSCRIPTION_FEE").idempotencyKey());
            if (debit == null || debit.getTransactionFlowId() == null || !account.getId().equals(debit.getAccountId())
                    || debit.getFeeAmount().compareTo(paid) != 0) throw new BusinessException(409, "原申购费流水不匹配");
            LedgerTraceContext refund = LedgerTraceContext.forOrder(order, "FEE_REFUND")
                    .withReversalOfFlow(debit.getTransactionFlowId()).withReversalOfFee(debit.getId());
            TransactionFlow flow = createTransactionFlow(refund, account.getId(), account.getCustomerId(), order.getProductId(),
                    "FEE_REFUND", refundAmount, released, released.add(refundAmount), "按实际成交额退回多收的申购费");
            recordClientFee(refund, account.getId(), order.getProductId(), flow.getId(), unfilled, refundAmount.negate(),
                    order.getClientFeeRate(), "SUBSCRIPTION_REFUND", "未成交申购退费");
        }
        account.setAvailableCash(released.add(refundAmount));
        account.setFrozenAmount(account.getFrozenAmount().subtract(principal));
        account.setTotalAsset(account.getTotalAsset().add(refundAmount));
    }

    private FeeDetail saveFee(LedgerTraceContext traceContext, Long accountId, Long productId, Long transactionFlowId,
                              BigDecimal base, BigDecimal feeAmount, BigDecimal feeRate, String feeType, String remark) {
        LedgerTraceContext feeTrace = traceContext.forFee(feeType);
        FeeDetail existing = findFeeByIdempotencyKey(feeTrace.idempotencyKey());
        if (existing != null) {
            return existing;
        }
        WealthAccount account = wealthAccountMapper.selectById(accountId);
        FeeDetail detail = new FeeDetail();
        detail.setFeeNo(businessNoAllocator.nextLedgerNo("FEE"));
        detail.setCustomerId(account == null ? null : account.getCustomerId());
        detail.setAccountId(accountId);
        detail.setProductId(productId);
        detail.setOrderId(traceContext.tradeOrderId());
        detail.setTradeOrderId(traceContext.tradeOrderId());
        detail.setSettlementId(traceContext.deliveryOrderId());
        detail.setTransactionFlowId(transactionFlowId);
        detail.setDeliveryOrderId(traceContext.deliveryOrderId());
        detail.setBusinessKey(traceContext.businessKey());
        detail.setSourceType(traceContext.sourceType());
        detail.setSourceId(traceContext.sourceId());
        detail.setReversalOfFeeId(traceContext.reversalOfFeeId());
        detail.setIdempotencyKey(feeTrace.idempotencyKey());
        detail.setFeeType(StringUtils.hasText(feeType) ? feeType : "SERVICE_FEE");
        detail.setFeeAmount(defaultZero(feeAmount));
        detail.setFeeDate(calendar.postingTime(accountId).toLocalDate());
        detail.setFeeRate(feeRate);
        detail.setCalculationBase(base);
        detail.setFeeDescription(remark);
        detail.setChargeDate(calendar.postingTime(accountId).toLocalDate());
        detail.setStatus(feeAmount.signum() < 0 ? "REFUNDED" : transactionFlowId == null ? "RECORDED_ONLY" : "DEBITED");
        detail.setCreateTime(LocalDateTime.now());
        detail.setRemark(remark);
        if (feeDetailMapper.insert(detail) != 1) {
            throw new BusinessException(500, "费用记录生成失败");
        }
        return detail;
    }

    @Override
    public void createTransactionFlow(Long accountId, Long customerId, Long productId, String flowType, BigDecimal amount,
                                      BigDecimal beforeAmount, BigDecimal afterAmount, String remark) {
        TransactionFlow flow = new TransactionFlow();
        flow.setAccountId(accountId);
        flow.setCustomerId(customerId);
        flow.setProductId(productId);
        String flowNo = businessNoAllocator.nextLedgerNo("TF");
        flow.setFlowNo(flowNo);
        flow.setBusinessKey(defaultBusinessKey(flowType, accountId, flowNo));
        flow.setSourceType(StringUtils.hasText(flowType) ? flowType : "LEDGER_FLOW");
        flow.setSourceId(accountId);
        flow.setIdempotencyKey("FLOW:" + flowNo);
        flow.setFlowType(flowType);
        flow.setAmount(defaultZero(amount));
        flow.setBeforeAmount(beforeAmount);
        flow.setAfterAmount(afterAmount);
        flow.setStatus("SUCCESS");
        flow.setFlowTime(calendar.postingTime(accountId));
        flow.setRemark(remark);
        transactionFlowMapper.insert(flow);
    }

    @Override
    public TransactionFlow createTransactionFlow(LedgerTraceContext traceContext, Long accountId, Long customerId, Long productId,
                                                 String flowType, BigDecimal amount, BigDecimal beforeAmount,
                                                 BigDecimal afterAmount, String remark) {
        requireTraceContext(traceContext, false);
        TransactionFlow existing = findFlowByIdempotencyKey(traceContext.idempotencyKey());
        if (existing != null) {
            return existing;
        }
        TransactionFlow flow = new TransactionFlow();
        flow.setAccountId(accountId);
        flow.setCustomerId(customerId);
        flow.setProductId(productId);
        flow.setTradeOrderId(traceContext.tradeOrderId());
        flow.setDeliveryOrderId(traceContext.deliveryOrderId());
        flow.setBusinessKey(traceContext.businessKey());
        flow.setSourceType(traceContext.sourceType());
        flow.setSourceId(traceContext.sourceId());
        flow.setReversalOfFlowId(traceContext.reversalOfFlowId());
        flow.setIdempotencyKey(traceContext.idempotencyKey());
        flow.setFlowNo(businessNoAllocator.nextLedgerNo("TF"));
        flow.setFlowType(flowType);
        flow.setAmount(defaultZero(amount));
        flow.setBeforeAmount(beforeAmount);
        flow.setAfterAmount(afterAmount);
        flow.setStatus("SUCCESS");
        flow.setFlowTime(calendar.postingTime(accountId));
        flow.setRemark(remark);
        if (transactionFlowMapper.insert(flow) != 1) {
            throw new BusinessException(500, "资金流水生成失败");
        }
        return flow;
    }

    @Override
    public PageResult<WealthAccountAsset> searchAssets(Long accountId, Integer pageNo, Integer pageSize) {
        return searchAssets(accountId, pageNo, pageSize, false);
    }

    @Override
    public PageResult<WealthAccountAsset> searchAssets(Long accountId, Integer pageNo, Integer pageSize, boolean includeTestData) {
        LambdaQueryWrapper<WealthAccountAsset> wrapper = new LambdaQueryWrapper<>();
        if (accountId != null) {
            wrapper.eq(WealthAccountAsset::getAccountId, accountId);
        }
        if (!includeTestData) {
            wrapper.inSql(WealthAccountAsset::getAccountId, "SELECT id FROM wealth_account WHERE is_test_data = 0");
        }
        wrapper.orderByDesc(WealthAccountAsset::getAssetDate).orderByDesc(WealthAccountAsset::getId);
        Page<WealthAccountAsset> page = wealthAccountAssetMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<IncomeDetail> searchIncomeDetails(Long accountId, Long productId, Long fundId, Integer pageNo, Integer pageSize) {
        return searchIncomeDetails(accountId, productId, fundId, pageNo, pageSize, false);
    }

    @Override
    public PageResult<IncomeDetail> searchIncomeDetails(Long accountId, Long productId, Long fundId, Integer pageNo, Integer pageSize, boolean includeTestData) {
        LambdaQueryWrapper<IncomeDetail> wrapper = new LambdaQueryWrapper<>();
        if (accountId != null) {
            wrapper.eq(IncomeDetail::getAccountId, accountId);
        }
        if (productId != null) {
            wrapper.eq(IncomeDetail::getProductId, productId);
        }
        if (fundId != null) {
            wrapper.eq(IncomeDetail::getFundId, fundId);
        }
        if (!includeTestData) {
            wrapper.inSql(IncomeDetail::getAccountId, "SELECT id FROM wealth_account WHERE is_test_data = 0");
        }
        wrapper.orderByDesc(IncomeDetail::getIncomeDate).orderByDesc(IncomeDetail::getId);
        Page<IncomeDetail> page = incomeDetailMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<FeeDetail> searchFeeDetails(Long accountId, Long productId, Integer pageNo, Integer pageSize) {
        return searchFeeDetails(accountId, productId, pageNo, pageSize, false);
    }

    @Override
    public PageResult<FeeDetail> searchFeeDetails(Long accountId, Long productId, Integer pageNo, Integer pageSize, boolean includeTestData) {
        LambdaQueryWrapper<FeeDetail> wrapper = new LambdaQueryWrapper<>();
        if (accountId != null) {
            wrapper.eq(FeeDetail::getAccountId, accountId);
        }
        if (productId != null) {
            wrapper.eq(FeeDetail::getProductId, productId);
        }
        if (!includeTestData) {
            wrapper.inSql(FeeDetail::getAccountId, "SELECT id FROM wealth_account WHERE is_test_data = 0");
        }
        wrapper.orderByDesc(FeeDetail::getFeeDate).orderByDesc(FeeDetail::getId);
        Page<FeeDetail> page = feeDetailMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<TransactionFlow> searchTransactionFlows(Long accountId, Long customerId, Long productId, String flowType,
                                                              Integer pageNo, Integer pageSize) {
        return searchTransactionFlows(accountId, customerId, productId, flowType, pageNo, pageSize, false);
    }

    @Override
    public PageResult<TransactionFlow> searchTransactionFlows(Long accountId, Long customerId, Long productId, String flowType,
                                                              Integer pageNo, Integer pageSize, boolean includeTestData) {
        LambdaQueryWrapper<TransactionFlow> wrapper = new LambdaQueryWrapper<>();
        if (accountId != null) {
            wrapper.eq(TransactionFlow::getAccountId, accountId);
        }
        if (customerId != null) {
            wrapper.eq(TransactionFlow::getCustomerId, customerId);
        }
        if (productId != null) {
            wrapper.eq(TransactionFlow::getProductId, productId);
        }
        if (StringUtils.hasText(flowType)) {
            wrapper.eq(TransactionFlow::getFlowType, flowType);
        }
        if (!includeTestData) {
            wrapper.inSql(TransactionFlow::getAccountId, "SELECT id FROM wealth_account WHERE is_test_data = 0");
        }
        wrapper.notLike(TransactionFlow::getFlowNo, "E2E")
                .notLike(TransactionFlow::getFlowNo, "DEMO")
                .notLike(TransactionFlow::getFlowNo, "TEST")
                .and(query -> query.isNull(TransactionFlow::getRemark)
                        .or()
                        .notLike(TransactionFlow::getRemark, "E2E")
                        .notLike(TransactionFlow::getRemark, "DEMO")
                        .notLike(TransactionFlow::getRemark, "TEST")
                        .notLike(TransactionFlow::getRemark, "Playwright")
                        .notLike(TransactionFlow::getRemark, "portfolio product")
                        .notLike(TransactionFlow::getRemark, "example.test"));
        wrapper.orderByDesc(TransactionFlow::getFlowTime).orderByDesc(TransactionFlow::getId);
        Page<TransactionFlow> page = transactionFlowMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    private <T> PageResult<T> toPageResult(Page<T> page) {
        return PageResult.<T>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal positionIncome(List<AccountPosition> positions) {
        return positions.stream()
                .map(position -> defaultZero(position.getMarketValue()).subtract(defaultZero(position.getCostAmount())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String defaultBusinessKey(String flowType, Long accountId, String flowNo) {
        String type = StringUtils.hasText(flowType) ? flowType : "LEDGER_FLOW";
        return type + ":ACCOUNT:" + accountId + ":FLOW:" + flowNo;
    }

    private void requireTraceContext(LedgerTraceContext traceContext, boolean requireDelivery) {
        if (traceContext == null
                || (traceContext.tradeOrderId() == null && !"ADVISORY_BILL".equals(traceContext.sourceType()))
                || !StringUtils.hasText(traceContext.businessKey())
                || !StringUtils.hasText(traceContext.sourceType())
                || traceContext.sourceId() == null
                || !StringUtils.hasText(traceContext.idempotencyKey())) {
            throw new BusinessException(400, "交易账务写入缺少结构化来源上下文");
        }
        if (requireDelivery && traceContext.deliveryOrderId() == null) {
            throw new BusinessException(400, "交割账务写入缺少交割单关联");
        }
    }

    private TransactionFlow findFlowByIdempotencyKey(String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            return null;
        }
        return transactionFlowMapper.selectOne(new LambdaQueryWrapper<TransactionFlow>()
                .eq(TransactionFlow::getIdempotencyKey, idempotencyKey)
                .last("LIMIT 1"));
    }

    private FeeDetail findFeeByIdempotencyKey(String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            return null;
        }
        return feeDetailMapper.selectOne(new LambdaQueryWrapper<FeeDetail>()
                .eq(FeeDetail::getIdempotencyKey, idempotencyKey)
                .last("LIMIT 1"));
    }
}
