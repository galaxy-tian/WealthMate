package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.trade.dto.RebalanceTaskCreateRequest.Target;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.trade.dto.RebalanceTaskAccountResponse;
import com.example.advisor.trade.dto.RebalanceTaskActionRequest;
import com.example.advisor.trade.dto.RebalanceTaskCreateRequest;
import com.example.advisor.trade.dto.RebalanceTaskDiffResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailItemResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse.AccountScreening;
import com.example.advisor.trade.dto.RebalanceTaskQueryRequest;
import com.example.advisor.trade.dto.RebalanceTaskResponse;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.dto.AccountRebalanceResponse;
import com.example.advisor.trade.entity.AccountRebalance;
import com.example.advisor.trade.entity.RebalanceApprovalLog;
import com.example.advisor.trade.entity.RebalanceComparisonSnapshot;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.RebalanceTaskAccount;
import com.example.advisor.trade.entity.RebalanceTaskDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.RebalanceApprovalLogMapper;
import com.example.advisor.trade.mapper.RebalanceComparisonSnapshotMapper;
import com.example.advisor.trade.mapper.RebalanceTaskAccountMapper;
import com.example.advisor.trade.mapper.RebalanceTaskDetailMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.RebalanceTaskService;
import com.example.advisor.trade.support.BusinessNoAllocator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RebalanceTaskServiceImpl implements RebalanceTaskService {

    private static final Set<String> EFFECTIVE_ORDER_STATUSES = Set.of(
            "CREATED", "PENDING_APPROVAL", "SUBMITTED", "PROCESSING", "PARTIAL_CONFIRMED", "CONFIRMED", "SUCCESS", "FAILED");

    private final RebalanceApprovalLogMapper approvalLogMapper;
    private final RebalanceTaskMapper rebalanceTaskMapper;
    private final RebalanceTaskAccountMapper rebalanceTaskAccountMapper;
    private final RebalanceTaskDetailMapper rebalanceTaskDetailMapper;
    private final RebalanceComparisonSnapshotMapper rebalanceComparisonSnapshotMapper;
    private final AccountRebalanceMapper accountRebalanceMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioHoldingMapper portfolioHoldingMapper;
    private final StrategyHoldingMapper strategyHoldingMapper;
    private final FundMapper fundMapper;
    private final BatchAllocation allocation;
    private final BusinessNoAllocator businessNoAllocator;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTask(RebalanceTaskCreateRequest request) {
        if (!StringUtils.hasText(request.getTaskName())) {
            throw new BusinessException(400, "任务名称不能为空");
        }

        PortfolioProduct product = getRequiredListedProduct(request.getProductId());
        var actor = WorkspaceAccess.requireOperator();
        if (!StringUtils.hasText(request.getTriggerReason())) throw new BusinessException(400, "调仓原因不能为空");
        requireStrategy(product);
        RebalanceTask task = new RebalanceTask();
        task.setCreatedBy(actor.id());
        task.setTaskNo(businessNoAllocator.nextRebalanceNo("RB"));
        task.setTaskName(request.getTaskName().trim());
        task.setProductId(request.getProductId());
        task.setStrategyId(product.getStrategyId());
        task.setSourceType("PRODUCT_REBALANCE");
        task.setTriggerReason(trimToNull(request.getTriggerReason()));
        task.setTaskStatus("DRAFT");
        task.setStatus("DRAFT");
        task.setOperatorName(actor.name());

        int insertCount = rebalanceTaskMapper.insert(task);
        if (insertCount != 1 || task.getId() == null) {
            throw new BusinessException(500, "rebalance task create failed");
        }
        List<RebalanceTaskDetail> details = ensureTaskDetailsGenerated(task, product);
        if (request.getTargets() != null) details = replaceTargets(task, details, request.getTargets());
        refreshTaskAmounts(task, details);
        return task.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTask(Long taskId, RebalanceTaskCreateRequest request) {
        RebalanceTask task = lockTask(taskId);
        if (!Set.of("DRAFT", "REJECTED", "CREATED", "PENDING").contains(effectiveStatus(task))
                || "ACCOUNT_REBALANCE".equals(task.getSourceType()) || tradeOrderMapper.selectCount(
                        new LambdaQueryWrapper<TradeOrder>().eq(TradeOrder::getTaskId, taskId)) > 0) {
            throw new BusinessException(400, "仅未送审或已驳回的组合草稿可以修改");
        }
        if (!task.getProductId().equals(request.getProductId())) throw new BusinessException(400, "不可切换原计划的产品");
        var actor = WorkspaceAccess.requireOperator();
        if (task.getCreatedBy() != null && !task.getCreatedBy().equals(actor.id()))
            throw new BusinessException(403, "仅原申请人可修订调仓计划");
        requireStrategy(getRequiredListedProduct(task.getProductId()));
        task.setCreatedBy(actor.id());
        task.setOperatorName(actor.name());
        task.setTaskName(request.getTaskName().trim());
        task.setTriggerReason(request.getTriggerReason().trim());
        task.setStatus("DRAFT");
        task.setTaskStatus("DRAFT");
        task.setApprovedAt(null);
        task.setApprovedBy(null);
        task.setRejectReason(null);
        rebalanceTaskMapper.clearReview(taskId);
        refreshTaskAmounts(task, replaceTargets(task, taskDetails(taskId), request.getTargets()));
    }

    private void requireStrategy(PortfolioProduct product) {
        if (product.getStrategyId() == null || rebalanceTaskMapper.activeStrategy(product.getStrategyId()) != 1)
            throw new BusinessException(400, "产品未关联有效目标策略");
    }

    private RebalanceTask lockTask(Long id) {
        RebalanceTask task = rebalanceTaskMapper.selectByIdForUpdate(id);
        if (task == null) throw new BusinessException(404, "调仓计划不存在");
        return task;
    }

    @Override
    public PageResult<RebalanceTaskResponse> searchTasks(RebalanceTaskQueryRequest request) {
        Page<RebalanceTaskResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<RebalanceTaskResponse> resultPage = rebalanceTaskMapper.selectTaskPage(page, request);
        resultPage.getRecords().forEach(this::logMissingProductAssociation);
        return PageResult.<RebalanceTaskResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public RebalanceTaskDetailResponse getTaskDetail(Long taskId) {
        RebalanceTaskResponse task = rebalanceTaskMapper.selectTaskDetail(taskId);
        if (task == null) {
            throw new BusinessException(404, "rebalance task does not exist");
        }
        logMissingProductAssociation(task);

        RebalanceTaskDetailResponse detail = new RebalanceTaskDetailResponse();
        detail.setTaskId(task.getTaskId());
        detail.setRevision(rebalanceTaskMapper.revision(taskId));
        detail.setRejectReason(rebalanceTaskMapper.selectById(taskId).getRejectReason());
        detail.setTaskNo(task.getTaskNo());
        detail.setTaskName(task.getTaskName());
        detail.setProductId(task.getProductId());
        detail.setProductCode(task.getProductCode());
        detail.setProductName(task.getProductName());
        detail.setRiskLevel(task.getRiskLevel());
        detail.setStrategyId(task.getStrategyId());
        detail.setStrategyCode(task.getStrategyCode());
        detail.setStrategyName(task.getStrategyName());
        detail.setRuleId(task.getRuleId());
        detail.setSourceType(task.getSourceType());
        detail.setTaskStatus(task.getTaskStatus());
        detail.setApprovalStatus(task.getApprovalStatus());
        detail.setExecutionStatus(task.getExecutionStatus());
        detail.setTriggerReason(task.getTriggerReason());
        detail.setStatus(task.getStatus());
        detail.setTotalAsset(task.getTotalAsset());
        detail.setEstimatedBuyAmount(task.getEstimatedBuyAmount());
        detail.setEstimatedSellAmount(task.getEstimatedSellAmount());
        detail.setEstimatedFee(task.getEstimatedFee());
        detail.setOperatorName(task.getOperatorName());
        detail.setConfirmTime(task.getConfirmTime());
        detail.setCompleteTime(task.getCompleteTime());
        detail.setCreatedAt(task.getCreatedAt());
        List<RebalanceTaskDetail> items = taskDetails(taskId);
        List<RebalanceComparisonSnapshot> snapshots = comparisonSnapshots(taskId);
        detail.setDetails(toDetailResponses(items));
        detail.setComparisons(toComparisonItems(snapshots));
        detail.setAccounts(rebalanceTaskAccountMapper.selectTaskAccountList(taskId));
        if (task.getProductId() != null && !"ACCOUNT_REBALANCE".equals(task.getSourceType())) {
            Set<Long> standard = originalFunds(items, snapshots);
            AccountScreening screening = previewAccounts(allocation.screen(task.getProductId(),standard,
                    BatchAllocation.targets(items,snapshots),false),standard);
            detail.setAccountScreening(screening);
            if (Set.of("DRAFT", "CREATED", "SUBMITTED", "PENDING", "UNDER_REVIEW", "PENDING_APPROVAL", "APPROVED")
                    .contains(String.valueOf(firstNonNull(task.getTaskStatus(), task.getStatus())))) {
                // Planned links in older tasks can predate the current holdings. Only show eligible accounts.
                detail.setAccounts(screening.getMatched());
            }
        }
        detail.setAccountRebalances(listRelatedAccountRebalances(task));
        detail.setOrders(tradeOrderMapper.selectOrderListByTaskId(taskId));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> validateTask(Long taskId) {
        RebalanceTask task = getRequiredTask(taskId);
        List<RebalanceTaskDetailItemResponse> details = listTaskDetails(taskId);
        if (CollectionUtils.isEmpty(details)) {
            return Map.of("status", "BLOCKED", "reasons", List.of("调仓明细为空"));
        }
        var targets=BatchAllocation.targets(storedDetails(taskId),comparisonSnapshots(taskId));
        BigDecimal targetWeight=targets.values().stream().map(this::defaultZero).reduce(BigDecimal.ZERO,BigDecimal::add);
        List<String> reasons = new ArrayList<>();
        String status = "PASS";
        if (!BatchAllocation.valid(targets)) {
            status = "BLOCKED";
            reasons.add("调仓后权重合计不是100%");
        }
        long distinctFundCount = details.stream().map(RebalanceTaskDetailItemResponse::getFundId).distinct().count();
        if (distinctFundCount != details.size()) {
            status = "BLOCKED";
            reasons.add("调仓明细存在重复基金");
        }
        if (task.getProductId() == null) {
            status = "BLOCKED";
            reasons.add("调仓计划未关联组合产品");
        }
        if (details.stream().anyMatch(i -> i.getFundCode() == null || i.getNewWeight() == null || i.getNewWeight().signum() < 0)) {
            status = "BLOCKED";
            reasons.add("基金或目标权重无效");
        }
        if (task.getProductId() != null) {
            var product = portfolioProductMapper.selectById(task.getProductId());
            if (product == null || !"LISTED".equals(product.getStatus()) || task.getStrategyId() == null
                    || !task.getStrategyId().equals(product.getStrategyId()) || rebalanceTaskMapper.activeStrategy(task.getStrategyId()) != 1) {
                status = "BLOCKED";
                reasons.add("组合未上架或关联策略已失效");
            }
        }
        if (reasons.isEmpty()) {
            reasons.add("权重合计、基金有效性、交易方向和产品状态校验通过");
        }
        return Map.of(
                "taskId", taskId,
                "status", status,
                "totalTargetWeight", targetWeight,
                "reasons", reasons);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitTask(Long taskId, RebalanceTaskActionRequest request) {
        RebalanceTask task = lockTask(taskId);
        String beforeStatus = effectiveStatus(task);
        if (!Set.of("DRAFT", "CREATED", "PENDING").contains(beforeStatus) || "ACCOUNT_REBALANCE".equals(task.getSourceType()))
            throw new BusinessException(400, "只有组合草稿可以送审，驳回后请先修订");
        var actor = WorkspaceAccess.requireOperator();
        if (task.getCreatedBy() != null && !task.getCreatedBy().equals(actor.id()))
            throw new BusinessException(403, "仅原申请人可送审");
        if (task.getProductId() == null) throw new BusinessException(400, "缺少关联产品，不能送审");
        var product = getRequiredListedProduct(task.getProductId());
        requireStrategy(product);
        if (!product.getStrategyId().equals(task.getStrategyId())) throw new BusinessException(400, "产品策略已变更，请重建计划");
        task.setCreatedBy(actor.id());
        task.setOperatorName(actor.name());
        Map<String, Object> validation = validateTask(taskId);
        if ("BLOCKED".equals(validation.get("status"))) {
            throw new BusinessException(400, "调仓校验未通过，不能提交审批");
        }
        // Freeze all approved targets, including unchanged components omitted from a strategy suggestion.
        List<RebalanceTaskDetail> items=storedDetails(taskId);
        var known=items.stream().map(RebalanceTaskDetail::getFundId).collect(Collectors.toSet());
        for(var c:comparisonSnapshots(taskId)) if(!known.contains(c.getFundId())) {
            var extra=new RebalanceTaskDetail();
            extra.setTaskId(taskId); extra.setFundId(c.getFundId());
            extra.setOldWeight(defaultZero(c.getBeforeWeight()));
            extra.setNewWeight(c.getTargetWeight());
            extra.setDiffWeight(extra.getNewWeight().subtract(extra.getOldWeight()));
            rebalanceTaskDetailMapper.insert(extra);
            items.add(extra);
        }
        refreshTaskAmounts(task,items);
        task.setStatus("UNDER_REVIEW");
        task.setTaskStatus("UNDER_REVIEW");
        task.setConfirmTime(LocalDateTime.now());
        task.setRejectReason(null);
        if (rebalanceTaskMapper.updateById(task) != 1) {
            throw new BusinessException(500, "rebalance task submit failed");
        }
        int revision = rebalanceTaskMapper.revision(taskId) + 1;
        rebalanceTaskMapper.snapshot(taskId, revision, null, actor.id());
        saveApprovalLog(taskId, beforeStatus, "UNDER_REVIEW", "SUBMIT",
                actionOpinion(request, "提交调仓审批"), "申请 V" + revision);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveTask(Long taskId, RebalanceTaskActionRequest request) {
        review(taskId, request, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmTask(Long taskId, RebalanceTaskActionRequest request) {
        review(taskId, request, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectTask(Long taskId, RebalanceTaskActionRequest request) {
        review(taskId, request, false);
    }

    private void review(Long taskId, RebalanceTaskActionRequest request, boolean approve) {
        RebalanceTask task = lockTask(taskId);
        String status = effectiveStatus(task);
        if (!Set.of("SUBMITTED", "UNDER_REVIEW", "PENDING_APPROVAL").contains(status))
            throw new BusinessException(400, "只有审批中的调仓计划可以复核");
        var actor = WorkspaceAccess.requireOperator();
        Long applicant = rebalanceTaskMapper.applicant(taskId);
        if (applicant == null) throw new BusinessException(400, "历史任务缺少可核验的送审记录，请重新发起");
        if (actor.id().equals(applicant) || actor.id().equals(task.getCreatedBy()))
            throw new BusinessException(403, "申请人与审批人必须分离，不能审批本人申请");
        WorkspaceAccess.requireReviewer();
        String opinion = actionOpinion(request, null);
        if (!StringUtils.hasText(opinion) || opinion.length() > 500)
            throw new BusinessException(400, "请填写审批意见或驳回原因（1–500 字）");
        int revision = rebalanceTaskMapper.revision(taskId);
        if (request.getRevision() == null || request.getRevision() != revision)
            throw new BusinessException(409, "送审版本已变更，请重新打开详情复核");
        String result = approve ? "APPROVED" : "REJECTED";
        task.setStatus(result);
        task.setTaskStatus(result);
        task.setApprovedBy(actor.id());
        task.setApprovedAt(LocalDateTime.now());
        task.setRejectReason(approve ? null : opinion);
        rebalanceTaskMapper.updateById(task);
        saveApprovalLog(taskId, status, result, result, opinion, "复核 V" + revision);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelTask(Long taskId, RebalanceTaskActionRequest request) {
        RebalanceTask task = lockTask(taskId);
        String status = effectiveStatus(task);
        if (!Set.of("DRAFT", "PENDING", "SUBMITTED", "UNDER_REVIEW", "CREATED", "PENDING_APPROVAL").contains(status)) {
            throw new BusinessException(400, "only unfinished task can be cancelled");
        }
        task.setStatus("CANCELLED");
        task.setTaskStatus("CANCELLED");
        task.setRejectReason(request == null ? null : trimToNull(request.getReason()));
        if (rebalanceTaskMapper.updateById(task) != 1) {
            throw new BusinessException(500, "rebalance task cancel failed");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<RebalanceTaskDetailItemResponse> listTaskDetails(Long taskId) {
        return toDetailResponses(taskDetails(taskId));
    }

    private List<RebalanceTaskDetail> taskDetails(Long taskId) {
        getRequiredTask(taskId);
        return storedDetails(taskId);
    }

    private List<RebalanceTaskDetail> storedDetails(Long taskId) {
        List<RebalanceTaskDetail> existing = rebalanceTaskDetailMapper.selectList(new LambdaQueryWrapper<RebalanceTaskDetail>()
                .eq(RebalanceTaskDetail::getTaskId, taskId)
                .orderByAsc(RebalanceTaskDetail::getId));
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RebalanceTaskDiffResponse getTaskDiff(Long taskId) {
        RebalanceTask task = getRequiredTask(taskId);
        List<RebalanceTaskDetailItemResponse> details = listTaskDetails(taskId);
        RebalanceTaskDiffResponse response = new RebalanceTaskDiffResponse();
        response.setTaskId(taskId);
        response.setProductId(task.getProductId());
        response.setDetails(details);
        for (RebalanceTaskDetailItemResponse detail : details) {
            RebalanceTaskDiffResponse.WeightItem before = new RebalanceTaskDiffResponse.WeightItem();
            before.setFundId(detail.getFundId());
            before.setFundCode(detail.getFundCode());
            before.setFundName(detail.getFundName());
            before.setWeight(detail.getOldWeight());
            response.getBeforeHoldings().add(before);

            RebalanceTaskDiffResponse.WeightItem after = new RebalanceTaskDiffResponse.WeightItem();
            after.setFundId(detail.getFundId());
            after.setFundCode(detail.getFundCode());
            after.setFundName(detail.getFundName());
            after.setWeight(detail.getNewWeight());
            response.getAfterHoldings().add(after);
        }
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public List<TradeOrderResponse> generateOrders(Long taskId) {
        RebalanceTask task = rebalanceTaskMapper.selectByIdForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(404, "rebalance task does not exist");
        }
        if ("ACCOUNT_REBALANCE".equals(task.getSourceType())) {
            throw new BusinessException(400, "单户调仓请从账户调仓入口制单");
        }
        if (hasEffectiveTaskOrders(taskId)) {
            return tradeOrderMapper.selectOrderListByTaskId(taskId).stream()
                    .filter(o -> !"ERROR_RETRY".equals(o.getOrderType()) && (o.getStatus() == null || EFFECTIVE_ORDER_STATUSES.contains(o.getStatus())))
                    .toList();
        }
        if (!"APPROVED".equals(task.getStatus())) {
            throw new BusinessException(400, "只有已审批通过的调仓任务可以生成交易单");
        }
        var product=getRequiredListedProduct(task.getProductId());
        requireStrategy(product);
        if(!product.getStrategyId().equals(task.getStrategyId()) || task.getApprovedAt()==null || task.getApprovedBy()==null)
            throw new BusinessException(409,"审批记录或产品策略已变化，请重新发起调仓");
        var standard=originalFunds(storedDetails(taskId),comparisonSnapshots(taskId));
        var targets=allocation.approved(taskId,task.getProductId());
        var accounts=allocation.screen(task.getProductId(),standard,targets,true).eligible();
        if (accounts.isEmpty())
            throw new BusinessException(409,"没有可执行的有效账户，请核对实际持仓、可用资金及在途委托");

        rebalanceTaskAccountMapper.delete(new LambdaQueryWrapper<RebalanceTaskAccount>()
                .eq(RebalanceTaskAccount::getTaskId, taskId));
        List<RebalanceTaskAccount> taskAccounts = new ArrayList<>(accounts.size());
        for (var plan:accounts) {
            var account=plan.account();
            RebalanceTaskAccount taskAccount = new RebalanceTaskAccount();
            taskAccount.setTaskId(taskId);
            taskAccount.setWealthAccountId(account.getId());
            taskAccount.setStatus("MATCHED");
            taskAccounts.add(taskAccount);
        }
        int taskAccountInsertCount = rebalanceTaskAccountMapper.batchInsert(taskAccounts);
        if (taskAccountInsertCount != taskAccounts.size()) {
            throw new BusinessException(500, "rebalance task account match failed");
        }

        try {
            for (var plan:accounts) {
                var account=plan.account();
                TradeOrder order = new TradeOrder();
                order.setOrderNo(businessNoAllocator.nextTradeOrderNo());
                order.setTaskId(taskId);
                order.setProductId(task.getProductId());
                order.setWealthAccountId(account.getId());
                order.setBusinessKey(rebalanceBusinessKey(taskId, account.getId()));
                order.setOrderType("REBALANCE");
                order.setSourceType("REBALANCE");
                order.setStatus("CREATED");
                int orderInsertCount = tradeOrderMapper.insert(order);
                if (orderInsertCount != 1 || order.getId() == null) {
                    throw new BusinessException(500, "trade order create failed");
                }

                List<TradeOrderItem> orderItems = new ArrayList<>();
                for (var leg:plan.legs()) {
                    if (leg.amount().signum()==0) continue;
                    TradeOrderItem orderItem = new TradeOrderItem();
                    orderItem.setOrderId(order.getId());
                    orderItem.setFundId(leg.fund());
                    orderItem.setDirection(leg.side());
                    orderItem.setAmount(leg.amount());
                    orderItem.setShareAmount(leg.sellUnits());
                    orderItem.setStatus("CREATED");
                    orderItems.add(orderItem);
                }
                if (orderItems.isEmpty()) throw new BusinessException(400, "账户没有可交易的差额，未制单");
                int itemInsertCount = tradeOrderItemMapper.batchInsert(orderItems);
                if (itemInsertCount != orderItems.size()) {
                    throw new BusinessException(500, "trade order item create failed");
                }
                tradeOrderMapper.notifyRebalanceOrder(order.getId());
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "同一调仓任务和账户已存在交易单，请刷新后查看");
        }

        task.setStatus("ORDER_GENERATED");
        task.setTaskStatus("ORDER_GENERATED");
        if (rebalanceTaskMapper.updateById(task) != 1) {
            throw new BusinessException(500, "rebalance task status update failed");
        }
        return tradeOrderMapper.selectOrderListByTaskId(taskId);
    }

    @Override
    public List<TradeOrderResponse> listTradeOrders(Long taskId) {
        getRequiredTask(taskId);
        return tradeOrderMapper.selectOrderListByTaskId(taskId);
    }

    private PortfolioProduct getRequiredListedProduct(Long productId) {
        PortfolioProduct product = getRequiredProduct(productId);
        if (!"LISTED".equals(product.getStatus())) {
            throw new BusinessException(400, "仅已上架组合产品可创建调仓任务");
        }
        return product;
    }

    private boolean hasEffectiveTaskOrders(Long taskId) {
        Long count = tradeOrderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getTaskId, taskId)
                .and(wrapper -> wrapper.ne(TradeOrder::getOrderType, "ERROR_RETRY").or().isNull(TradeOrder::getOrderType))
                .in(TradeOrder::getStatus, EFFECTIVE_ORDER_STATUSES));
        return count != null && count > 0;
    }

    private String rebalanceBusinessKey(Long taskId, Long accountId) {
        return "REB:" + taskId + ":ACCOUNT:" + accountId;
    }

    private PortfolioProduct getRequiredProduct(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        return product;
    }

    private RebalanceTask getRequiredTask(Long taskId) {
        RebalanceTask task = rebalanceTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(404, "rebalance task does not exist");
        }
        return task;
    }

    private List<RebalanceTaskDetail> ensureTaskDetailsGenerated(RebalanceTask task, PortfolioProduct product) {
        List<RebalanceTaskDetail> existing = rebalanceTaskDetailMapper.selectList(new LambdaQueryWrapper<RebalanceTaskDetail>()
                .eq(RebalanceTaskDetail::getTaskId, task.getId())
                .orderByAsc(RebalanceTaskDetail::getId));
        if (!CollectionUtils.isEmpty(existing)) {
            return existing;
        }

        List<PortfolioHolding> currentHoldings = portfolioHoldingMapper.selectList(new LambdaQueryWrapper<PortfolioHolding>()
                .eq(PortfolioHolding::getProductId, task.getProductId())
                .orderByAsc(PortfolioHolding::getSortNo)
                .orderByAsc(PortfolioHolding::getId));
        List<StrategyHolding> targetHoldings = strategyHoldingMapper.selectList(new LambdaQueryWrapper<StrategyHolding>()
                .eq(StrategyHolding::getStrategyId, product.getStrategyId())
                .orderByAsc(StrategyHolding::getSortNo)
                .orderByAsc(StrategyHolding::getId));
        if (CollectionUtils.isEmpty(currentHoldings)) {
            throw new BusinessException(400, "组合未配置标准持仓");
        }
        if (CollectionUtils.isEmpty(targetHoldings)) {
            throw new BusinessException(400, "目标策略未配置持仓");
        }

        var before = weights(currentHoldings.stream().map(i -> new Target(i.getFundId(), i.getTargetWeight())).toList());
        var after = weights(targetHoldings.stream().map(i -> new Target(i.getFundId(), i.getTargetWeight())).toList());
        return storeWeights(task, before, after);
    }

    private Map<Long, BigDecimal> weights(List<Target> targets) {
        if (CollectionUtils.isEmpty(targets)) throw new BusinessException(400, "调仓明细为空");
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        for (Target item : targets) {
            if (item == null || item.fundId() == null || item.weight() == null || item.weight().signum() <= 0
                    || item.weight().stripTrailingZeros().scale() > 6 || item.weight().compareTo(BigDecimal.ONE) > 0)
                throw new BusinessException(400, "请选择基金并填写有效正权重，百分数最多四位小数");
            if (result.putIfAbsent(item.fundId(), item.weight()) != null) throw new BusinessException(400, "调仓明细存在重复基金");
        }
        if (result.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(BigDecimal.ONE) != 0)
            throw new BusinessException(400, "权重合计必须为100%");
        var funds = fundMapper.selectBatchIds(result.keySet());
        if (funds.size() != result.size() || funds.stream().anyMatch(f -> !Integer.valueOf(1).equals(f.getStatus())))
            throw new BusinessException(400, "存在无效基金");
        return result;
    }

    private List<RebalanceTaskDetail> replaceTargets(RebalanceTask task, List<RebalanceTaskDetail> items, List<Target> targets) {
        List<RebalanceComparisonSnapshot> snapshots = comparisonSnapshots(task.getId());
        List<Target> original = snapshots.isEmpty()
                ? items.stream().map(i -> new Target(i.getFundId(), firstNonNull(i.getOldWeight(), i.getCurrentWeight()))).toList()
                : snapshots.stream().map(i -> new Target(i.getFundId(), i.getBeforeWeight())).toList();
        var before = weights(original.stream().filter(i -> defaultZero(i.weight()).signum() > 0).toList());
        return storeWeights(task, before, weights(targets));
    }

    private List<RebalanceTaskDetail> storeWeights(RebalanceTask task, Map<Long, BigDecimal> oldWeights, Map<Long, BigDecimal> newWeights) {
        rebalanceComparisonSnapshotMapper.delete(new LambdaQueryWrapper<RebalanceComparisonSnapshot>()
                .eq(RebalanceComparisonSnapshot::getTaskId, task.getId()));
        Set<Long> fundIds = new LinkedHashSet<>();
        fundIds.addAll(oldWeights.keySet());
        fundIds.addAll(newWeights.keySet());
        rebalanceTaskDetailMapper.delete(new LambdaQueryWrapper<RebalanceTaskDetail>()
                .eq(RebalanceTaskDetail::getTaskId, task.getId()));
        List<RebalanceTaskDetail> details = new ArrayList<>();
        for (Long fundId : fundIds) {
            BigDecimal oldWeight = oldWeights.getOrDefault(fundId, BigDecimal.ZERO);
            BigDecimal newWeight = newWeights.getOrDefault(fundId, BigDecimal.ZERO);
            BigDecimal diffWeight = newWeight.subtract(oldWeight).setScale(6, RoundingMode.HALF_UP);
            RebalanceTaskDetail detail = new RebalanceTaskDetail();
            detail.setTaskId(task.getId());
            detail.setFundId(fundId);
            detail.setOldWeight(oldWeight);
            detail.setNewWeight(newWeight);
            detail.setDiffWeight(diffWeight);
            if (rebalanceTaskDetailMapper.insert(detail) != 1) {
                throw new BusinessException(500, "rebalance task detail create failed");
            }
            var snapshot = new RebalanceComparisonSnapshot();
            snapshot.setTaskId(task.getId());
            snapshot.setFundId(fundId);
            snapshot.setBeforeWeight(oldWeight);
            snapshot.setAfterWeight(newWeight);
            snapshot.setTargetWeight(newWeight);
            rebalanceComparisonSnapshotMapper.insert(snapshot);
            details.add(detail);
        }
        return details;
    }

    private List<RebalanceTaskDetailItemResponse> toDetailResponses(List<RebalanceTaskDetail> details) {
        if (CollectionUtils.isEmpty(details)) {
            return List.of();
        }
        List<Long> fundIds = details.stream().map(RebalanceTaskDetail::getFundId).distinct().toList();
        Map<Long, Fund> fundMap = fundMapper.selectBatchIds(fundIds).stream()
                .collect(Collectors.toMap(Fund::getId, Function.identity()));
        return details.stream()
                .map(detail -> {
                    Fund fund = fundMap.get(detail.getFundId());
                    RebalanceTaskDetailItemResponse response = new RebalanceTaskDetailItemResponse();
                    response.setDetailId(detail.getId());
                    response.setTaskId(detail.getTaskId());
                    response.setFundId(detail.getFundId());
                    response.setFundCode(fund == null ? null : fund.getFundCode());
                    response.setFundName(fund == null ? null : fund.getFundName());
                    response.setCurrentWeight(firstNonNull(detail.getCurrentWeight(), detail.getOldWeight()));
                    response.setTargetWeight(firstNonNull(detail.getTargetWeight(), detail.getNewWeight()));
                    response.setWeightDeviation(firstNonNull(detail.getWeightDeviation(), detail.getDiffWeight()));
                    response.setCurrentMarketValue(detail.getCurrentMarketValue());
                    response.setTargetMarketValue(detail.getTargetMarketValue());
                    response.setAdjustmentDirection(firstNonNull(detail.getAdjustmentDirection(), detail.getTradeDirection()));
                    response.setAdjustmentAmount(firstNonNull(detail.getAdjustmentAmount(), detail.getEstimateAmount()));
                    response.setEstimatedShare(detail.getEstimatedShare());
                    response.setReason(detail.getReason());
                    response.setOldWeight(detail.getOldWeight());
                    response.setNewWeight(detail.getNewWeight());
                    response.setDiffWeight(detail.getDiffWeight());
                    response.setTradeDirection(detail.getTradeDirection());
                    response.setEstimateAmount(detail.getEstimateAmount());
                    return response;
                })
                .toList();
    }

    private List<RebalanceComparisonSnapshot> comparisonSnapshots(Long taskId) {
        return rebalanceComparisonSnapshotMapper.selectList(new LambdaQueryWrapper<RebalanceComparisonSnapshot>()
                .eq(RebalanceComparisonSnapshot::getTaskId, taskId)
                .orderByAsc(RebalanceComparisonSnapshot::getId));
    }

    private List<RebalanceTaskDetailResponse.ComparisonItem> toComparisonItems(List<RebalanceComparisonSnapshot> snapshots) {
        if (CollectionUtils.isEmpty(snapshots)) {
            return List.of();
        }
        List<Long> fundIds = snapshots.stream().map(RebalanceComparisonSnapshot::getFundId).distinct().toList();
        Map<Long, Fund> fundMap = fundMapper.selectBatchIds(fundIds).stream()
                .collect(Collectors.toMap(Fund::getId, Function.identity()));
        return snapshots.stream().map(snapshot -> {
            Fund fund = fundMap.get(snapshot.getFundId());
            RebalanceTaskDetailResponse.ComparisonItem item = new RebalanceTaskDetailResponse.ComparisonItem();
            item.setFundId(snapshot.getFundId());
            item.setFundCode(fund == null ? null : fund.getFundCode());
            item.setFundName(fund == null ? null : fund.getFundName());
            item.setBeforeWeight(snapshot.getBeforeWeight());
            item.setAfterWeight(snapshot.getAfterWeight());
            item.setTargetWeight(snapshot.getTargetWeight());
            item.setBeforeMarketValue(snapshot.getBeforeMarketValue());
            item.setAfterMarketValue(snapshot.getAfterMarketValue());
            return item;
        }).toList();
    }

    private List<AccountRebalanceResponse> listRelatedAccountRebalances(RebalanceTaskResponse task) {
        if (!"ACCOUNT_REBALANCE".equals(task.getSourceType())) return List.of();
        Long plan = rebalanceTaskMapper.accountPlan(task.getTaskId());
        AccountRebalance linked = plan == null ? null : accountRebalanceMapper.selectById(plan);
        return linked == null ? List.of() : List.of(toAccountRebalanceResponse(linked));
    }

    private AccountRebalanceResponse toAccountRebalanceResponse(AccountRebalance rebalance) {
        WealthAccount account = rebalance.getAccountId() == null ? null : wealthAccountMapper.selectById(rebalance.getAccountId());
        PortfolioProduct product = rebalance.getProductId() == null ? null : portfolioProductMapper.selectById(rebalance.getProductId());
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
        return response;
    }

    private Set<Long> originalFunds(List<RebalanceTaskDetail> details, List<RebalanceComparisonSnapshot> comparisons) {
        // Strategy suggestions may omit unchanged funds. Their before-snapshot is the complete set.
        if (!comparisons.isEmpty()) {
            return comparisons.stream().filter(c -> defaultZero(c.getBeforeWeight()).signum() > 0)
                    .map(RebalanceComparisonSnapshot::getFundId)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        return details.stream()
                .filter(d -> defaultZero(firstNonNull(d.getOldWeight(), d.getCurrentWeight())).signum() > 0)
                .map(RebalanceTaskDetail::getFundId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private AccountScreening previewAccounts(BatchAllocation.Batch batch, Set<Long> standard) {
        var matches=batch.plans();
        Set<Long> ids = new LinkedHashSet<>(standard);
        matches.forEach(m -> {
            ids.addAll(m.held());
            m.legs().forEach(leg->ids.add(leg.fund()));
        });
        Map<Long, String> labels = ids.isEmpty() ? Map.of() : fundMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Fund::getId, f -> f.getFundCode() + " " + f.getFundName()));
        Function<Long, String> label = id -> labels.getOrDefault(id, "基金 #" + id);
        AccountScreening result = new AccountScreening();
        result.setStandardFunds(standard.stream().map(label).toList());
        result.setBusinessDay(batch.date());
        for (var match : matches) {
            WealthAccount account = match.account();
            RebalanceTaskAccountResponse row = new RebalanceTaskAccountResponse();
            row.setWealthAccountId(account.getId());
            row.setAccountNo(account.getAccountNo());
            row.setCustomerNo(account.getCustomerNo());
            row.setCustomerName(account.getCustomerName());
            row.setHeldFunds(match.held().stream().map(label).toList());
            if (match.eligible()) {
                row.setStatus("MATCHED");
                row.setAllocatable(match.asset());
                row.setEstimatedFee(match.fees());
                row.setPlannedTrades(match.legs().stream().filter(l->l.amount().signum()>0)
                        .map(l->new RebalanceTaskAccountResponse.Trade(label.apply(l.fund()),l.current(),l.target(),l.side(),l.amount(),l.fee())).toList());
                result.getMatched().add(row);
                result.setMatchedAsset(result.getMatchedAsset().add(match.asset()));
            } else {
                List<String> reasons = new ArrayList<>();
                reasons.add(match.excluded());
                if (standard.isEmpty()) {
                    reasons.add("缺少调仓前标准持仓");
                } else {
                    standard.stream().filter(id -> !match.held().contains(id)).forEach(id -> reasons.add("缺少 " + label.apply(id)));
                    match.held().stream().filter(id -> !standard.contains(id)).forEach(id -> reasons.add("多持 " + label.apply(id)));
                }
                row.setStatus("EXCLUDED");
                row.setExclusionReason(String.join("；", reasons));
                result.getExcluded().add(row);
            }
        }
        if (standard.isEmpty()) result.setBlockedReason("缺少调仓前标准持仓，无法批量制单");
        else if (result.getMatched().isEmpty()) result.setBlockedReason("没有可执行账户，请查看排除原因");
        return result;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String effectiveStatus(RebalanceTask task) {
        if (task.getStrategyId() == null) {
            return task.getStatus();
        }
        return StringUtils.hasText(task.getTaskStatus()) ? task.getTaskStatus() : task.getStatus();
    }

    private <T> T firstNonNull(T first, T second) {
        return first == null ? second : first;
    }

    private void saveApprovalLog(Long taskId, String beforeStatus, String afterStatus, String result,
                                 String opinion, String role) {
        RebalanceApprovalLog log = new RebalanceApprovalLog();
        log.setTaskId(taskId);
        log.setApprovalNo(businessNoAllocator.nextRebalanceNo("RA"));
        log.setApprovalRole(role);
        log.setBeforeStatus(beforeStatus);
        log.setAfterStatus(afterStatus);
        log.setApprovalResult(result);
        log.setApprovalOpinion(opinion);
        var actor = WorkspaceAccess.requireOperator();
        log.setApproverId(actor.id());
        log.setApproverName(actor.name());
        log.setApprovalTime(LocalDateTime.now());
        approvalLogMapper.insert(log);
    }

    private String firstText(String... values) {
        if (values == null || values.length == 0) {
            return null;
        }
        String fallback = values[values.length - 1];
        for (int i = 0; i < values.length - 1; i++) {
            if (StringUtils.hasText(values[i])) {
                return values[i].trim();
            }
        }
        return fallback;
    }

    private String actionOpinion(RebalanceTaskActionRequest request, String fallback) {
        if (request == null) {
            return fallback;
        }
        return firstText(request.getReason(), request.getApprovalOpinion(), request.getOpinion(), fallback);
    }

    private void logMissingProductAssociation(RebalanceTaskResponse task) {
        if (task != null && !StringUtils.hasText(task.getProductName())) {
            log.warn("调仓任务组合产品信息缺失 taskId={}, taskNo={}, productId={}, strategyId={}, strategyCode={}, strategyName={}",
                    task.getTaskId(), task.getTaskNo(), task.getProductId(), task.getStrategyId(),
                    task.getStrategyCode(), task.getStrategyName());
        }
    }

    // Model weights remain the comparison baseline. Monetary totals are the sum of actual
    // account instructions, never a net offset between customers trading in opposite directions.
    private void refreshTaskAmounts(RebalanceTask task, List<RebalanceTaskDetail> details) {
        var snapshots=comparisonSnapshots(task.getId());
        var plans=allocation.screen(task.getProductId(),originalFunds(details,snapshots),
                BatchAllocation.targets(details,snapshots),false).eligible();
        task.setTotalAsset(plans.stream().map(BatchAllocation.Plan::asset).reduce(BigDecimal.ZERO,BigDecimal::add));
        task.setEstimatedBuyAmount(plans.stream().map(p->p.sum("BUY")).reduce(BigDecimal.ZERO,BigDecimal::add));
        task.setEstimatedSellAmount(plans.stream().map(p->p.sum("SELL")).reduce(BigDecimal.ZERO,BigDecimal::add));
        task.setEstimatedFee(plans.stream().map(BatchAllocation.Plan::fees).reduce(BigDecimal.ZERO,BigDecimal::add));
        for (var d:details) {
            var legs=plans.stream().flatMap(p->p.legs().stream()).filter(l->l.fund().equals(d.getFundId())).toList();
            BigDecimal buy=BigDecimal.ZERO, sell=BigDecimal.ZERO, before=BigDecimal.ZERO, target=BigDecimal.ZERO;
            for(var leg:legs) {
                if ("BUY".equals(leg.side())) buy=buy.add(leg.amount());
                if ("SELL".equals(leg.side())) sell=sell.add(leg.amount());
                before=before.add(leg.current()); target=target.add(leg.target());
            }
            var side=buy.signum()>0 ? sell.signum()>0?"MIXED":"BUY" : sell.signum()>0?"SELL":"HOLD";
            d.setTradeDirection(side); d.setAdjustmentDirection(side);
            d.setEstimateAmount(buy.add(sell)); d.setAdjustmentAmount(buy.add(sell));
            d.setCurrentMarketValue(before); d.setTargetMarketValue(target);
            d.setReason(plans.isEmpty()?"暂无可执行账户":"逐户试算 · 买入 "+buy.setScale(2)+" 元，卖出 "+sell.setScale(2)+" 元");
            rebalanceTaskDetailMapper.updateById(d);
            for (var s:snapshots) if(s.getFundId().equals(d.getFundId())) {
                s.setBeforeMarketValue(before); s.setAfterMarketValue(target);
                rebalanceComparisonSnapshotMapper.updateById(s);
            }
        }
        rebalanceTaskMapper.updateById(task);
    }
}
