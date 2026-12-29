package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.trade.entity.RebalanceApprovalLog;
import com.example.advisor.trade.mapper.RebalanceApprovalLogMapper;
import com.example.advisor.trade.dto.AccountRebalanceCreateRequest.Limit;
import com.example.advisor.trade.dto.AccountRebalanceCreateRequest.Suggestion;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.trade.dto.AccountDeviationItemResponse;
import com.example.advisor.trade.dto.AccountDeviationResponse;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.dto.AccountRebalanceActionRequest;
import com.example.advisor.trade.dto.AccountRebalanceCreateRequest;
import com.example.advisor.trade.dto.AccountRebalancePreviewResponse;
import com.example.advisor.trade.dto.AccountRebalanceQueryRequest;
import com.example.advisor.trade.dto.AccountRebalanceResponse;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.dto.ValidationResultResponse;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.AccountRebalance;
import com.example.advisor.trade.entity.AccountRebalanceDetail;
import com.example.advisor.trade.entity.AccountRebalanceSnapshot;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.RebalanceTaskAccount;
import com.example.advisor.trade.entity.RebalanceTaskDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.AccountRebalanceDetailMapper;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.AccountRebalanceSnapshotMapper;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.RebalanceTaskAccountMapper;
import com.example.advisor.trade.mapper.RebalanceTaskDetailMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountRebalanceService;
import com.example.advisor.trade.service.WealthAccountService;
import com.example.advisor.trade.support.BusinessNoAllocator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AccountRebalanceServiceImpl implements AccountRebalanceService {

    private static final BigDecimal MIN_TRADE_AMOUNT = BigDecimal.valueOf(1);
    private static final Set<String> EFFECTIVE_ORDER_STATUSES = Set.of(
            "CREATED", "PENDING_APPROVAL", "SUBMITTED", "PROCESSING", "PARTIAL_CONFIRMED", "CONFIRMED", "SUCCESS", "FAILED");

    private final RebalanceApprovalLogMapper logs;
    private final AccountRebalanceMapper accountRebalanceMapper;
    private final AccountRebalanceDetailMapper detailMapper;
    private final AccountRebalanceSnapshotMapper snapshotMapper;
    private final RebalanceTaskMapper rebalanceTaskMapper;
    private final RebalanceTaskAccountMapper rebalanceTaskAccountMapper;
    private final RebalanceTaskDetailMapper rebalanceTaskDetailMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioProductRuleMapper feeRules;
    private final FundCharges charges;
    private final FundMapper fundMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final WealthAccountService wealthAccountService;
    private final BusinessNoAllocator businessNoAllocator;

    @Override
    public PageResult<AccountRebalanceResponse> search(AccountRebalanceQueryRequest request) {
        LambdaQueryWrapper<AccountRebalance> wrapper = new LambdaQueryWrapper<AccountRebalance>()
                .eq(request.getAccountId() != null, AccountRebalance::getAccountId, request.getAccountId())
                .apply(StringUtils.hasText(request.getAccountNo()),
                        "account_id IN (SELECT id FROM wealth_account WHERE INSTR(UPPER(account_no), {0}) > 0)",
                        upper(request.getAccountNo()))
                .eq(request.getProductId() != null, AccountRebalance::getProductId, request.getProductId())
                .apply(StringUtils.hasText(request.getRebalanceNo()),
                        "INSTR(UPPER(rebalance_no), {0}) > 0", upper(request.getRebalanceNo()))
                .eq(StringUtils.hasText(request.getStatus()), AccountRebalance::getStatus,
                        upper(request.getStatus()))
                .orderByDesc(AccountRebalance::getId);
        Page<AccountRebalance> page = accountRebalanceMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        return PageResult.<AccountRebalanceResponse>builder()
                .records(page.getRecords().stream().map(item -> toResponse(item, false)).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public AccountRebalanceResponse getDetail(Long id) {
        return toResponse(getRequiredRebalance(id), true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AccountRebalanceCreateRequest request) {
        var actor = WorkspaceAccess.requireOperator();
        WealthAccount account = wealthAccountMapper.lockById(request.getAccountId());
        if (account == null || !"ACTIVE".equals(account.getStatus())) throw new BusinessException(400, "请选择有效财富账户");
        PortfolioProduct product = getRequiredProduct(request.getProductId());
        if (!request.getProductId().equals(account.getProductId())) {
            throw new BusinessException(400, "财富账户不属于该组合产品");
        }
        AccountDeviationResponse deviation = wealthAccountService.analyzeDeviation(account.getId());

        if (deviation.getStandardHoldings().isEmpty()) throw new BusinessException(400, "缺少组合标准持仓");
        verifySuggestions(deviation.getDeviations(), request.getExpectedSuggestions());
        reduceSuggestions(deviation, request.getLimits());
        if (deviation.getDeviations().stream().noneMatch(i -> Set.of("BUY", "SELL").contains(i.getAdjustmentDirection())))
            throw new BusinessException(400, "没有需要交易的明细，未生成方案");
        AccountRebalance rebalance = new AccountRebalance();
        rebalance.setRebalanceNo(businessNoAllocator.nextRebalanceNo("AR"));
        rebalance.setAccountId(account.getId());
        rebalance.setCustomerId(account.getCustomerId());
        rebalance.setProductId(product.getId());
        rebalance.setStrategyId(product.getStrategyId());
        rebalance.setRebalanceReason(firstText(request.getRebalanceReason(), "HOLDING_DEVIATION"));
        rebalance.setTotalAsset(account.getTotalAsset());
        rebalance.setAvailableAmount(account.getAvailableCash());
        rebalance.setBeforeRiskLevel(product.getRiskLevel());
        rebalance.setAfterRiskLevel(product.getRiskLevel());
        rebalance.setMaxDeviation(deviation.getMaxDeviation());
        rebalance.setCreatorName(actor.name());
        rebalance.setStatus("ANALYZED");
        accountRebalanceMapper.insert(rebalance);
        if (rebalance.getId() == null) {
            throw new BusinessException(500, "账户调仓创建失败");
        }
        saveDetailsAndSnapshots(rebalance, deviation);
        refreshAmounts(rebalance);
        syncApprovalTask(rebalance);
        return rebalance.getId();
    }

    @Override
    public AccountRebalancePreviewResponse preview(Long id) {
        AccountRebalance rebalance = getRequiredRebalance(id);
        AccountRebalancePreviewResponse response = new AccountRebalancePreviewResponse();
        response.setAccountRebalanceId(rebalance.getId());
        response.setAccountId(rebalance.getAccountId());
        response.setStatus(rebalance.getStatus());
        response.setEstimatedBuyAmount(rebalance.getEstimatedBuyAmount());
        response.setEstimatedSellAmount(rebalance.getEstimatedSellAmount());
        response.setEstimatedFee(rebalance.getEstimatedFee());
        response.setMaxDeviation(rebalance.getMaxDeviation());
        response.setValidation(validate(id));
        response.setSuggestions(loadDetailItems(rebalance.getId()));
        response.setBeforeHoldings(loadSnapshotItems(rebalance.getId(), "BEFORE"));
        response.setStandardHoldings(loadSnapshotItems(rebalance.getId(), "STANDARD"));
        response.setAfterHoldings(loadSnapshotItems(rebalance.getId(), "AFTER"));
        response.getAssetAllocationChanges().add("账户调仓仅调整目标账户的基金持仓，不修改组合产品标准权重。");
        response.getRiskChanges().add("调仓后风险等级保持为：" + firstText(rebalance.getAfterRiskLevel(), "组合风险等级"));
        return response;
    }

    @Override
    public ValidationResultResponse validate(Long id) {
        AccountRebalance rebalance = getRequiredRebalance(id);
        return check(rebalance, false);
    }

    private final FundingCalendar fundingCalendar;

    private ValidationResultResponse check(AccountRebalance rebalance, boolean lock) {
        WealthAccount account = lock ? wealthAccountMapper.lockById(rebalance.getAccountId()) : getRequiredAccount(rebalance.getAccountId());
        if (account == null || !"ACTIVE".equals(account.getStatus()) || !rebalance.getProductId().equals(account.getProductId()))
            throw new BusinessException(400, "账户无效或不属于该组合产品");
        List<AccountRebalanceDetail> details = storedDetails(rebalance);
        ValidationResultResponse result = new ValidationResultResponse();
        result.setStatus("PASS");
        BigDecimal buyAmount = details.stream()
                .filter(item -> "BUY".equals(item.getAdjustmentDirection()))
                .map(item -> defaultZero(item.getAdjustmentAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (details.stream().noneMatch(d -> Set.of("BUY", "SELL").contains(d.getAdjustmentDirection()) && defaultZero(d.getAdjustmentAmount()).compareTo(MIN_TRADE_AMOUNT) >= 0)) {
            result.setStatus("BLOCKED");
            result.getReasons().add("没有需要交易的明细");
        }
        BigDecimal required = buyAmount.add(defaultZero(rebalance.getEstimatedFee()));
        BigDecimal sale = details.stream().filter(d -> "SELL".equals(d.getAdjustmentDirection()))
                .map(d -> defaultZero(d.getAdjustmentAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (fundingCalendar.enabled() && required.compareTo(defaultZero(account.getAvailableCash())) > 0
                && sale.add(defaultZero(account.getAvailableCash())).compareTo(required) >= 0 && sale.signum() > 0) {
            result.getReasons().add("需分日执行：先卖出，待全部到账后重新预检买入，不得直接动用预计卖出款");
        } else if (required.compareTo(defaultZero(account.getAvailableCash())) > 0 && buyAmount.signum() > 0) {
            result.setStatus("BLOCKED");
            result.getReasons().add("可用资金不足：可用 " + account.getAvailableCash() + " 元，拟买入 " + buyAmount + " 元，预计费用 " + rebalance.getEstimatedFee() + " 元");
        }
        for (AccountRebalanceDetail detail : details) {
            if (!"SELL".equals(detail.getAdjustmentDirection())) {
                continue;
            }
            BigDecimal available = accountPositionMapper.selectList(new LambdaQueryWrapper<AccountPosition>()
                    .eq(AccountPosition::getWealthAccountId, account.getId())
                    .eq(AccountPosition::getFundId, detail.getFundId()).last(lock, "FOR UPDATE"))
                    .stream().map(i -> defaultZero(i.getShareAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (defaultZero(detail.getEstimatedShare()).signum() <= 0 || available.compareTo(detail.getEstimatedShare()) < 0) {
                result.setStatus("BLOCKED");
                result.getReasons().add("卖出份额不足或缺少有效净值：可用 " + available + " 份，拟卖出 " + detail.getEstimatedShare() + " 份");
                break;
            }
        }
        if (result.getReasons().isEmpty()) {
            result.getReasons().add("账户资金、份额和调仓明细校验通过");
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, AccountRebalanceActionRequest request) {
        AccountRebalance rebalance = locked(id);
        if (!Set.of("ANALYZED", "VALIDATED", "DRAFT").contains(rebalance.getStatus())) {
            throw new BusinessException(400, "当前账户调仓状态不能确认");
        }
        var approval = requireApproval(rebalance);
        ValidationResultResponse validation = check(rebalance, true);
        if ("BLOCKED".equals(validation.getStatus())) {
            throw new BusinessException(400, String.join("；", validation.getReasons()));
        }
        rebalance.setStatus("CONFIRMED");
        String opinion = request == null ? null : firstText(request.getOpinion(), request.getReason());
        if (opinion == null || opinion.length() > 500) throw new BusinessException(400, "请填写确认意见（1–500 字）");
        rebalance.setConfirmerName(WorkspaceAccess.requireOperator().name());
        rebalance.setConfirmOpinion(opinion);
        rebalance.setApprovedBy(approval.getApprovedBy());
        rebalance.setApprovedAt(approval.getApprovedAt());
        rebalance.setConfirmedAt(LocalDateTime.now());
        accountRebalanceMapper.updateById(rebalance);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, AccountRebalanceActionRequest request) {
        confirm(id, request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, AccountRebalanceActionRequest request) {
        throw new BusinessException(400, "请从关联调仓审批任务复核并填写驳回原因");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, AccountRebalanceActionRequest request) {
        AccountRebalance rebalance = locked(id);
        if (!Set.of("DRAFT", "ANALYZED", "VALIDATED", "CONFIRMED").contains(rebalance.getStatus())) {
            throw new BusinessException(400, "当前账户调仓状态不能取消");
        }
        RebalanceTask linked = rebalanceTaskMapper.approvalFor(id);
        if (linked != null) {
            linked = rebalanceTaskMapper.selectByIdForUpdate(linked.getId());
            if (!"REJECTED".equals(linked.getStatus())) {
                linked.setStatus("CANCELLED");
                linked.setTaskStatus("CANCELLED");
                rebalanceTaskMapper.updateById(linked);
            }
        }
        rebalance.setStatus("CANCELLED");
        rebalance.setRejectReason(firstText(request == null ? null : request.getReason(), "运营人员取消账户调仓"));
        accountRebalanceMapper.updateById(rebalance);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradeOrderResponse generateOrder(Long id) {
        List<TradeOrderResponse> orders = generateOrders(id);
        return orders.isEmpty() ? null : orders.get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<TradeOrderResponse> generateOrders(Long id) {
        AccountRebalance rebalance = accountRebalanceMapper.selectByIdForUpdate(id);
        if (rebalance == null) {
            throw new BusinessException(404, "账户调仓不存在");
        }
        TradeOrder effectiveOrder = findEffectiveAccountRebalanceOrder(id);
        if (effectiveOrder != null) {
            if (rebalance.getTradeOrderId() == null || !rebalance.getTradeOrderId().equals(effectiveOrder.getId())) {
                rebalance.setTradeOrderId(effectiveOrder.getId());
                accountRebalanceMapper.updateById(rebalance);
            }
            return List.of(toOrderResponse(effectiveOrder));
        }
        if (rebalance.getTradeOrderId() != null) {
            throw new BusinessException(400, "原交易单已取消、已驳回或失效，需重新创建账户调仓方案");
        }
        if (!"CONFIRMED".equals(rebalance.getStatus())) {
            throw new BusinessException(400, "账户调仓需先确认后才能生成交易单");
        }
        var approval = requireApproval(rebalance);
        var validation = check(rebalance, true);
        if ("BLOCKED".equals(validation.getStatus())) throw new BusinessException(400, String.join("；", validation.getReasons()));
        List<AccountRebalanceDetail> details = storedDetails(rebalance).stream()
                .filter(item -> Set.of("BUY", "SELL").contains(item.getAdjustmentDirection()))
                .filter(item -> defaultZero(item.getAdjustmentAmount()).compareTo(MIN_TRADE_AMOUNT) >= 0)
                .toList();
        if (CollectionUtils.isEmpty(details)) {
            throw new BusinessException(400, "账户调仓没有需要交易的明细");
        }

        TradeOrder order = new TradeOrder();
        order.setOrderNo(businessNoAllocator.nextTradeOrderNo());
        order.setTaskId(approval.getId());
        order.setProductId(rebalance.getProductId());
        order.setWealthAccountId(rebalance.getAccountId());
        order.setAccountRebalanceId(rebalance.getId());
        order.setBusinessKey(accountRebalanceBusinessKey(rebalance.getId()));
        order.setOrderType("ACCOUNT_REBALANCE");
        order.setSourceType("ACCOUNT_REBALANCE");
        order.setStatus("CREATED");
        try {
            tradeOrderMapper.insert(order);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "该账户调仓已存在交易单，请刷新后查看");
        }
        if (order.getId() == null) {
            throw new BusinessException(500, "账户调仓交易单生成失败");
        }

        List<TradeOrderItem> items = new ArrayList<>();
        for (AccountRebalanceDetail detail : details) {
            TradeOrderItem item = new TradeOrderItem();
            item.setOrderId(order.getId());
            item.setFundId(detail.getFundId());
            item.setDirection(detail.getAdjustmentDirection());
            item.setAmount(detail.getAdjustmentAmount().setScale(2, RoundingMode.HALF_UP));
            item.setShareAmount("SELL".equals(detail.getAdjustmentDirection()) ? detail.getEstimatedShare() : null);
            item.setStatus("CREATED");
            items.add(item);
        }
        int inserted = tradeOrderItemMapper.batchInsert(items);
        if (inserted != items.size()) {
            throw new BusinessException(500, "账户调仓交易单明细生成失败");
        }
        tradeOrderMapper.notifyRebalanceOrder(order.getId());
        approval.setStatus("ORDER_GENERATED");
        approval.setTaskStatus("ORDER_GENERATED");
        rebalanceTaskMapper.updateById(approval);
        rebalance.setTradeOrderId(order.getId());
        rebalance.setStatus("ORDER_GENERATED");
        accountRebalanceMapper.updateById(rebalance);
        return List.of(toOrderResponse(order));
    }

    private void saveDetailsAndSnapshots(AccountRebalance rebalance, AccountDeviationResponse deviation) {
        detailMapper.delete(new LambdaQueryWrapper<AccountRebalanceDetail>()
                .eq(AccountRebalanceDetail::getAccountRebalanceId, rebalance.getId()));
        snapshotMapper.delete(new LambdaQueryWrapper<AccountRebalanceSnapshot>()
                .eq(AccountRebalanceSnapshot::getAccountRebalanceId, rebalance.getId()));
        for (AccountDeviationItemResponse item : deviation.getDeviations()) {
            AccountRebalanceDetail detail = new AccountRebalanceDetail();
            detail.setAccountRebalanceId(rebalance.getId());
            detail.setFundId(item.getFundId());
            detail.setStandardWeight(item.getStandardWeight());
            detail.setCurrentWeight(item.getCurrentWeight());
            detail.setWeightDeviation(item.getWeightDeviation());
            detail.setCurrentMarketValue(item.getCurrentMarketValue());
            detail.setTargetMarketValue(item.getTargetMarketValue());
            detail.setAdjustmentDirection(item.getAdjustmentDirection());
            detail.setAdjustmentAmount(item.getAdjustmentAmount());
            detail.setEstimatedShare(item.getEstimatedShare());
            detail.setAdjustmentReason(item.getAdjustmentReason());
            detailMapper.insert(detail);
            addSnapshot(rebalance.getId(), "BEFORE", item.getFundId(), item.getCurrentWeight(), item.getCurrentMarketValue(), item.getCurrentShare());
            addSnapshot(rebalance.getId(), "STANDARD", item.getFundId(), item.getStandardWeight(), item.getTargetMarketValue(), null);
            int sign = "SELL".equals(item.getAdjustmentDirection()) ? -1 : "BUY".equals(item.getAdjustmentDirection()) ? 1 : 0;
            BigDecimal after = item.getCurrentMarketValue().add(item.getAdjustmentAmount().multiply(BigDecimal.valueOf(sign)));
            BigDecimal weight = rebalance.getTotalAsset().signum() > 0 ? after.divide(rebalance.getTotalAsset(), 6, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            addSnapshot(rebalance.getId(), "AFTER", item.getFundId(), weight, after,
                    item.getCurrentShare().add(defaultZero(item.getEstimatedShare()).multiply(BigDecimal.valueOf(sign))));
        }
    }

    private void syncApprovalTask(AccountRebalance rebalance) {
        WealthAccount account = getRequiredAccount(rebalance.getAccountId());
        RebalanceTask task = new RebalanceTask();
        task.setTaskNo(businessNoAllocator.nextRebalanceNo("RB"));
        task.setTaskName(firstText(account.getCustomerName(), account.getAccountNo(), "客户") + "账户调仓审批");
        task.setProductId(rebalance.getProductId());
        task.setStrategyId(rebalance.getStrategyId());
        task.setSourceType("ACCOUNT_REBALANCE");
        task.setTaskStatus("PENDING_APPROVAL");
        task.setStatus("PENDING_APPROVAL");
        task.setTriggerReason("账户调仓 " + rebalance.getRebalanceNo() + "："
                + firstText(rebalance.getRebalanceReason(), "客户账户持仓偏离目标组合，生成调仓建议"));
        task.setTotalAsset(rebalance.getTotalAsset());
        task.setEstimatedBuyAmount(rebalance.getEstimatedBuyAmount());
        task.setEstimatedSellAmount(rebalance.getEstimatedSellAmount());
        task.setEstimatedFee(rebalance.getEstimatedFee());
        var actor = WorkspaceAccess.requireOperator();
        task.setCreatedBy(actor.id());
        task.setOperatorName(actor.name());
        if (rebalanceTaskMapper.insert(task) != 1 || task.getId() == null) {
            throw new BusinessException(500, "调仓审批任务生成失败");
        }

        RebalanceTaskAccount taskAccount = new RebalanceTaskAccount();
        taskAccount.setTaskId(task.getId());
        taskAccount.setWealthAccountId(account.getId());
        taskAccount.setStatus("MATCHED");
        if (rebalanceTaskAccountMapper.insert(taskAccount) != 1) {
            throw new BusinessException(500, "调仓审批账户关联生成失败");
        }

        List<AccountRebalanceDetail> details = detailMapper.selectList(new LambdaQueryWrapper<AccountRebalanceDetail>()
                .eq(AccountRebalanceDetail::getAccountRebalanceId, rebalance.getId())
                .orderByAsc(AccountRebalanceDetail::getId));
        for (AccountRebalanceDetail detail : details) {
            RebalanceTaskDetail taskDetail = new RebalanceTaskDetail();
            taskDetail.setTaskId(task.getId());
            taskDetail.setFundId(detail.getFundId());
            taskDetail.setCurrentWeight(detail.getCurrentWeight());
            taskDetail.setTargetWeight(detail.getStandardWeight());
            taskDetail.setWeightDeviation(detail.getWeightDeviation());
            taskDetail.setCurrentMarketValue(detail.getCurrentMarketValue());
            taskDetail.setTargetMarketValue(detail.getTargetMarketValue());
            taskDetail.setAdjustmentDirection(detail.getAdjustmentDirection());
            taskDetail.setAdjustmentAmount(detail.getAdjustmentAmount());
            taskDetail.setEstimatedShare(detail.getEstimatedShare());
            taskDetail.setReason(detail.getAdjustmentReason());
            taskDetail.setOldWeight(detail.getCurrentWeight());
            taskDetail.setNewWeight(detail.getStandardWeight());
            taskDetail.setDiffWeight(detail.getStandardWeight() == null || detail.getCurrentWeight() == null
                    ? null
                    : detail.getStandardWeight().subtract(detail.getCurrentWeight()).setScale(6, RoundingMode.HALF_UP));
            taskDetail.setTradeDirection(detail.getAdjustmentDirection());
            taskDetail.setEstimateAmount(detail.getAdjustmentAmount());
            rebalanceTaskDetailMapper.insert(taskDetail);
        }
        rebalanceTaskMapper.snapshot(task.getId(), 1, rebalance.getId(), actor.id());
        var log = new RebalanceApprovalLog();
        log.setTaskId(task.getId());
        log.setApprovalNo(businessNoAllocator.nextRebalanceNo("RA"));
        log.setApproverId(actor.id());
        log.setApproverName(actor.name());
        log.setApprovalRole("申请 V1");
        log.setApprovalResult("SUBMIT");
        log.setBeforeStatus("ANALYZED");
        log.setAfterStatus(task.getStatus());
        log.setApprovalTime(LocalDateTime.now());
        log.setApprovalOpinion("单户调仓送审：" + rebalance.getRebalanceNo());
        logs.insert(log);
    }

    private List<AccountRebalanceDetail> storedDetails(AccountRebalance rebalance) {
        List<AccountRebalanceDetail> details = detailMapper.selectList(new LambdaQueryWrapper<AccountRebalanceDetail>()
                .eq(AccountRebalanceDetail::getAccountRebalanceId, rebalance.getId())
                .orderByAsc(AccountRebalanceDetail::getId));
        return details;
    }

    private AccountRebalance locked(Long id) {
        var plan = accountRebalanceMapper.selectByIdForUpdate(id);
        if (plan == null) throw new BusinessException(404, "账户调仓不存在");
        return plan;
    }

    private RebalanceTask requireApproval(AccountRebalance plan) {
        var linked = rebalanceTaskMapper.approvalFor(plan.getId());
        if (linked == null) throw new BusinessException(400, "原方案无可核验的审批编号，请新建账户调仓方案");
        var task = rebalanceTaskMapper.selectByIdForUpdate(linked.getId());
        if (!"APPROVED".equals(task.getStatus()) || !"ACCOUNT_REBALANCE".equals(task.getSourceType())
                || !plan.getProductId().equals(task.getProductId()) || task.getApprovedBy() == null
                || task.getApprovedBy().equals(task.getCreatedBy()))
            throw new BusinessException(400, "关联审批尚未通过，请先独立复核");
        return task;
    }

    // Check the full set before applying reductions: a new fund must never be added silently.
    static void verifySuggestions(List<AccountDeviationItemResponse> current, List<Suggestion> expected) {
        if (expected == null) return;
        var byFund = new HashMap<Long, AccountDeviationItemResponse>();
        for (var item : current) byFund.put(item.getFundId(), item);
        for (var seen : expected) {
            var item = seen == null ? null : byFund.remove(seen.fundId());
            if (item == null || !Objects.equals(item.getAdjustmentDirection(), seen.adjustmentDirection())
                    || !sameNumber(item.getAdjustmentAmount(), seen.adjustmentAmount())
                    || !sameNumber(item.getEstimatedShare(), seen.estimatedShare())
                    || !sameNumber(item.getCurrentShare(), seen.currentShare())
                    || !sameNumber(item.getCurrentMarketValue(), seen.currentMarketValue())
                    || !sameNumber(item.getTargetMarketValue(), seen.targetMarketValue())) {
                throw new BusinessException(409, "持仓或调仓建议已变化，请重新查询持仓并核对执行数量");
            }
        }
        if (!byFund.isEmpty()) throw new BusinessException(409, "持仓标的已变化，请重新查询持仓并核对执行数量");
    }

    private static boolean sameNumber(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private void reduceSuggestions(AccountDeviationResponse deviation, List<Limit> limits) {
        if (limits == null) return;
        Set<Long> seen = new java.util.HashSet<>();
        for (Limit limit : limits) {
            if (limit == null || !seen.add(limit.fundId()) || limit.quantity() == null || limit.quantity().signum() < 0)
                throw new BusinessException(400, "缩减明细无效或重复");
            var row = deviation.getDeviations().stream().filter(i -> i.getFundId().equals(limit.fundId())).findFirst()
                    .orElseThrow(() -> new BusinessException(400, "基金不属于本户建议"));
            boolean sell = "SELL".equals(limit.direction());
            BigDecimal maximum = sell ? row.getEstimatedShare() : row.getAdjustmentAmount();
            if (!(sell || "BUY".equals(limit.direction())) || !row.getAdjustmentDirection().equals(limit.direction())
                    || maximum == null || limit.quantity().compareTo(maximum) > 0 || limit.quantity().stripTrailingZeros().scale() > (sell ? 6 : 2))
                throw new BusinessException(400, "持仓已变更或调整超出原建议，请重新分析");
            if (limit.quantity().compareTo(maximum) == 0) continue;
            BigDecimal ratio = limit.quantity().divide(maximum, 16, RoundingMode.HALF_UP);
            row.setEstimatedShare(sell ? limit.quantity() : defaultZero(row.getEstimatedShare()).multiply(ratio).setScale(6, RoundingMode.HALF_UP));
            row.setAdjustmentAmount(sell ? row.getAdjustmentAmount().multiply(ratio).setScale(2, RoundingMode.HALF_UP) : limit.quantity());
            row.setAdjustmentReason("按账户执行能力缩减，标准权重保持不变");
            if (limit.quantity().signum() == 0) row.setAdjustmentDirection("HOLD");
            else if (row.getAdjustmentAmount().compareTo(MIN_TRADE_AMOUNT) < 0) throw new BusinessException(400, "执行金额须至少1元或填写0跳过");
        }
    }

    private void refreshAmounts(AccountRebalance rebalance) {
        List<AccountRebalanceDetail> details = detailMapper.selectList(new LambdaQueryWrapper<AccountRebalanceDetail>()
                .eq(AccountRebalanceDetail::getAccountRebalanceId, rebalance.getId()));
        BigDecimal buy = details.stream()
                .filter(item -> "BUY".equals(item.getAdjustmentDirection()))
                .map(item -> defaultZero(item.getAdjustmentAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sell = details.stream()
                .filter(item -> "SELL".equals(item.getAdjustmentDirection()))
                .map(item -> defaultZero(item.getAdjustmentAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        rebalance.setEstimatedBuyAmount(buy);
        rebalance.setEstimatedSellAmount(sell);
        BigDecimal fee=BigDecimal.ZERO;
        for (var d:details) {
            String side=d.getAdjustmentDirection();
            if (!Set.of("BUY","SELL").contains(side) || defaultZero(d.getAdjustmentAmount()).signum()<=0) continue;
            fee=fee.add(charges.estimate(rebalance.getProductId(),rebalance.getAccountId(),d.getFundId(),side,
                    d.getAdjustmentAmount(),d.getEstimatedShare(),TradeFeeRates.resolve(feeRules,rebalance.getProductId(),side)));
        }
        rebalance.setEstimatedFee(fee);
        accountRebalanceMapper.updateById(rebalance);
    }

    private void addSnapshot(Long rebalanceId, String type, Long fundId, BigDecimal weight, BigDecimal value, BigDecimal share) {
        AccountRebalanceSnapshot snapshot = new AccountRebalanceSnapshot();
        snapshot.setAccountRebalanceId(rebalanceId);
        snapshot.setSnapshotType(type);
        snapshot.setFundId(fundId);
        snapshot.setWeight(weight);
        snapshot.setMarketValue(value);
        snapshot.setShare(share);
        snapshotMapper.insert(snapshot);
    }

    private AccountRebalanceResponse toResponse(AccountRebalance rebalance, boolean detail) {
        WealthAccount account = wealthAccountMapper.selectById(rebalance.getAccountId());
        PortfolioProduct product = portfolioProductMapper.selectById(rebalance.getProductId());
        TradeOrder order = rebalance.getTradeOrderId() == null ? null : tradeOrderMapper.selectById(rebalance.getTradeOrderId());
        AccountRebalanceResponse response = new AccountRebalanceResponse();
        response.setAccountRebalanceId(rebalance.getId());
        response.setRebalanceNo(rebalance.getRebalanceNo());
        response.setAccountId(rebalance.getAccountId());
        response.setCustomerId(rebalance.getCustomerId());
        response.setAccountNo(account == null ? null : account.getAccountNo());
        response.setCustomerNo(account == null ? null : account.getCustomerNo());
        response.setCustomerName(account == null ? null : account.getCustomerName());
        response.setProductId(rebalance.getProductId());
        response.setProductCode(product == null ? null : product.getProductCode());
        response.setProductName(product == null ? null : product.getProductName());
        response.setStrategyId(rebalance.getStrategyId());
        response.setTradeOrderId(rebalance.getTradeOrderId());
        response.setTradeOrderNo(order == null ? null : order.getOrderNo());
        response.setTradeOrderStatus(order == null ? null : order.getStatus());
        response.setRebalanceReason(rebalance.getRebalanceReason());
        response.setTotalAsset(rebalance.getTotalAsset());
        response.setAvailableAmount(rebalance.getAvailableAmount());
        response.setBeforeRiskLevel(rebalance.getBeforeRiskLevel());
        response.setAfterRiskLevel(rebalance.getAfterRiskLevel());
        response.setMaxDeviation(rebalance.getMaxDeviation());
        response.setEstimatedBuyAmount(rebalance.getEstimatedBuyAmount());
        response.setEstimatedSellAmount(rebalance.getEstimatedSellAmount());
        response.setEstimatedFee(rebalance.getEstimatedFee());
        response.setCreatorName(rebalance.getCreatorName());
        response.setConfirmerName(rebalance.getConfirmerName());
        response.setConfirmOpinion(rebalance.getConfirmOpinion());
        response.setApprovedBy(rebalance.getApprovedBy());
        response.setApprovedAt(rebalance.getApprovedAt());
        response.setRejectReason(rebalance.getRejectReason());
        response.setStatus(rebalance.getStatus());
        response.setCreatedAt(rebalance.getCreatedAt());
        response.setUpdatedAt(rebalance.getUpdatedAt());
        response.setConfirmedAt(rebalance.getConfirmedAt());
        response.setCompletedAt(rebalance.getCompletedAt());
        var approval = rebalanceTaskMapper.approvalFor(rebalance.getId());
        if (approval != null) {
            response.setApprovalTaskId(approval.getId());
            response.setApprovalTaskNo(approval.getTaskNo());
            response.setApprovalStatus(approval.getStatus());
        }
        if (detail) {
            response.setDetails(loadDetailItems(rebalance.getId()));
            response.setBeforeHoldings(loadSnapshotItems(rebalance.getId(), "BEFORE"));
            response.setStandardHoldings(loadSnapshotItems(rebalance.getId(), "STANDARD"));
            response.setAfterHoldings(loadSnapshotItems(rebalance.getId(), "AFTER"));
            if (order != null) {
                response.getOrders().add(toOrderResponse(order));
                List<DeliveryOrderResponse> settlements = deliveryOrderMapper.selectOrderDeliveryList(order.getId());
                response.setSettlements(settlements);
            }
        }
        return response;
    }

    private List<AccountDeviationItemResponse> loadDetailItems(Long rebalanceId) {
        return detailMapper.selectList(new LambdaQueryWrapper<AccountRebalanceDetail>()
                        .eq(AccountRebalanceDetail::getAccountRebalanceId, rebalanceId)
                        .orderByAsc(AccountRebalanceDetail::getId))
                .stream()
                .map(this::toDeviationItem)
                .toList();
    }

    private List<AccountDeviationItemResponse> loadSnapshotItems(Long rebalanceId, String type) {
        return snapshotMapper.selectList(new LambdaQueryWrapper<AccountRebalanceSnapshot>()
                        .eq(AccountRebalanceSnapshot::getAccountRebalanceId, rebalanceId)
                        .eq(AccountRebalanceSnapshot::getSnapshotType, type)
                        .orderByAsc(AccountRebalanceSnapshot::getId))
                .stream()
                .map(snapshot -> {
                    Fund fund = fundMapper.selectById(snapshot.getFundId());
                    AccountDeviationItemResponse item = new AccountDeviationItemResponse();
                    item.setFundId(snapshot.getFundId());
                    item.setFundCode(fund == null ? null : fund.getFundCode());
                    item.setFundName(fund == null ? null : fund.getFundName());
                    item.setCurrentWeight(snapshot.getWeight());
                    item.setCurrentMarketValue(snapshot.getMarketValue());
                    item.setEstimatedShare(snapshot.getShare());
                    return item;
                })
                .toList();
    }

    private AccountDeviationItemResponse toDeviationItem(AccountRebalanceDetail detail) {
        Fund fund = fundMapper.selectById(detail.getFundId());
        AccountDeviationItemResponse item = new AccountDeviationItemResponse();
        item.setFundId(detail.getFundId());
        item.setFundCode(fund == null ? null : fund.getFundCode());
        item.setFundName(fund == null ? null : fund.getFundName());
        item.setStandardWeight(detail.getStandardWeight());
        item.setCurrentWeight(detail.getCurrentWeight());
        item.setWeightDeviation(detail.getWeightDeviation());
        item.setCurrentMarketValue(detail.getCurrentMarketValue());
        item.setTargetMarketValue(detail.getTargetMarketValue());
        item.setAdjustmentDirection(detail.getAdjustmentDirection());
        item.setAdjustmentAmount(detail.getAdjustmentAmount());
        item.setEstimatedShare(detail.getEstimatedShare());
        item.setAdjustmentReason(detail.getAdjustmentReason());
        item.setDeviationStatus(WealthAccountServiceImpl.resolveDeviationStatus(defaultZero(item.getStandardWeight()),
                defaultZero(item.getCurrentWeight()), defaultZero(item.getWeightDeviation())));
        return item;
    }

    private TradeOrderResponse toOrderResponse(TradeOrder order) {
        WealthAccount account = wealthAccountMapper.selectById(order.getWealthAccountId());
        PortfolioProduct product = portfolioProductMapper.selectById(order.getProductId());
        TradeOrderResponse response = new TradeOrderResponse();
        response.setOrderId(order.getId());
        response.setOrderNo(order.getOrderNo());
        response.setTaskId(order.getTaskId());
        response.setProductId(order.getProductId());
        response.setProductName(product == null ? null : product.getProductName());
        response.setWealthAccountId(order.getWealthAccountId());
        response.setAccountRebalanceId(order.getAccountRebalanceId());
        response.setOriginalOrderId(order.getOriginalOrderId());
        response.setOriginalDeliveryId(order.getOriginalDeliveryId());
        response.setErrorRecordId(order.getErrorRecordId());
        response.setOriginalFundId(order.getOriginalFundId());
        response.setReplacementFundId(order.getReplacementFundId());
        response.setAccountNo(account == null ? null : account.getAccountNo());
        response.setCustomerNo(account == null ? null : account.getCustomerNo());
        response.setCustomerName(account == null ? null : account.getCustomerName());
        response.setOrderType(order.getOrderType());
        response.setSourceType(order.getSourceType());
        response.setStatus(order.getStatus());
        response.setRejectReason(order.getRejectReason());
        response.setSubmittedAt(order.getSubmittedAt());
        response.setCreatedAt(order.getCreatedAt());
        return response;
    }

    private AccountRebalance getRequiredRebalance(Long id) {
        AccountRebalance rebalance = accountRebalanceMapper.selectById(id);
        if (rebalance == null) {
            throw new BusinessException(404, "账户调仓不存在");
        }
        return rebalance;
    }

    private TradeOrder findEffectiveAccountRebalanceOrder(Long accountRebalanceId) {
        return tradeOrderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getAccountRebalanceId, accountRebalanceId)
                .eq(TradeOrder::getOrderType, "ACCOUNT_REBALANCE")
                .in(TradeOrder::getStatus, EFFECTIVE_ORDER_STATUSES)
                .orderByAsc(TradeOrder::getId)
                .last("LIMIT 1"));
    }

    private String accountRebalanceBusinessKey(Long accountRebalanceId) {
        return "AR:" + accountRebalanceId;
    }

    private WealthAccount getRequiredAccount(Long accountId) {
        WealthAccount account = wealthAccountMapper.selectById(accountId);
        if (account == null) {
            throw new BusinessException(404, "财富账户不存在");
        }
        return account;
    }

    private PortfolioProduct getRequiredProduct(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        return product;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String upper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : null;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
