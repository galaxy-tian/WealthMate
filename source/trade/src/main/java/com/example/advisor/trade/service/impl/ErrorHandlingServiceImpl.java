package com.example.advisor.trade.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundReturnMapper;
import com.example.advisor.fund.mapper.FundRiskMetricMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.ErrorHandlingTaskQueryRequest;
import com.example.advisor.trade.dto.ErrorHandlingTaskResponse;
import com.example.advisor.trade.dto.ErrorReplaceFundRequest;
import com.example.advisor.trade.dto.ErrorTradeActionRequest;
import com.example.advisor.trade.dto.ErrorTradeCandidateResponse;
import com.example.advisor.trade.dto.ErrorTradeLogResponse;
import com.example.advisor.trade.dto.ErrorTradeQueryRequest;
import com.example.advisor.trade.dto.ErrorTradeResponse;
import com.example.advisor.trade.dto.ValidationResultResponse;
import com.example.advisor.trade.dto.RetrySummary;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.ErrorHandlingTask;
import com.example.advisor.trade.entity.ErrorTradeHandleLog;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.ErrorTradeReplacementCandidate;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorHandlingTaskMapper;
import com.example.advisor.trade.mapper.ErrorTradeHandleLogMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.ErrorTradeReplacementCandidateMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.ErrorHandlingService;
import com.example.advisor.trade.service.TradeOrderService;
import com.example.advisor.trade.support.BusinessNoGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ErrorHandlingServiceImpl implements ErrorHandlingService {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;
    private static final long SHOWCASE_ERROR_RECORD_ID = 3853L;
    private static final Set<String> ERROR_TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED", "IGNORED");
    private static final Set<String> CAN_PLAN = Set.of("OPEN", "ANALYZING", "REPLACEMENT_SELECTED", "PARTIAL_RESOLVED");

    private final ErrorHandlingTaskMapper errorHandlingTaskMapper;
    private final ErrorTradeRecordMapper errorTradeRecordMapper;
    private final ErrorTradeHandleLogMapper errorTradeHandleLogMapper;
    private final ErrorTradeReplacementCandidateMapper candidateMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final FundMapper fundMapper;
    private final FundCompanyMapper fundCompanyMapper;
    private final FundRiskMetricMapper fundRiskMetricMapper;
    private final FundReturnMapper fundReturnMapper;
    private final TradeOrderService tradeOrderService;
    private final TradeParentStatusAggregator parentStatusAggregator;

    @Override
    public PageResult<ErrorHandlingTaskResponse> searchErrorTasks(ErrorHandlingTaskQueryRequest request) {
        Page<ErrorHandlingTaskResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<ErrorHandlingTaskResponse> resultPage = errorHandlingTaskMapper.selectErrorTaskPage(page, request);
        return PageResult.<ErrorHandlingTaskResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public PageResult<ErrorTradeResponse> searchErrorTrades(ErrorTradeQueryRequest request) {
        QueryWrapper<ErrorTradeRecord> wrapper = buildErrorTradeListWrapper(request);
        if (StringUtils.hasText(request.getKeyword())) {
            var historic = errorTradeRecordMapper.matchingRetryIds(request.getKeyword().trim());
            List<ErrorTradeResponse> filtered = toListResponses(errorTradeRecordMapper.selectList(wrapper)).stream()
                    .filter(record -> matchesKeyword(record, request.getKeyword()) || historic.contains(record.getErrorId()))
                    .toList();
            long pageNo = request.getPageNo();
            long pageSize = request.getPageSize();
            int from = (int) Math.min(filtered.size(), Math.max(0, (pageNo - 1) * pageSize));
            int to = (int) Math.min(filtered.size(), from + pageSize);
            return PageResult.<ErrorTradeResponse>builder()
                    .records(filtered.subList(from, to))
                    .total(filtered.size())
                    .pageNo(pageNo)
                    .pageSize(pageSize)
                    .build();
        }
        Page<ErrorTradeRecord> page = errorTradeRecordMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        List<ErrorTradeResponse> records = toListResponses(page.getRecords());
        return PageResult.<ErrorTradeResponse>builder()
                .records(records)
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    private QueryWrapper<ErrorTradeRecord> buildErrorTradeListWrapper(ErrorTradeQueryRequest request) {
        QueryWrapper<ErrorTradeRecord> wrapper = new QueryWrapper<ErrorTradeRecord>()
                .eq(StringUtils.hasText(request.getErrorType()), "error_type", upper(request.getErrorType()))
                .eq(StringUtils.hasText(request.getHandleStatus()), "handle_status", upper(request.getHandleStatus()))
                .eq(request.getProductId() != null, "product_id", request.getProductId())
                .eq(request.getAccountId() != null, "account_id", request.getAccountId())
                .ge(request.getStartDate() != null, "create_time",
                        request.getStartDate() == null ? null : request.getStartDate().atStartOfDay())
                .lt(request.getEndDate() != null, "create_time",
                        request.getEndDate() == null ? null : request.getEndDate().plusDays(1).atStartOfDay());
        if (!request.isIncludeTestData()) {
            wrapper.inSql("account_id", "SELECT id FROM wealth_account WHERE is_test_data = 0");
        }
        return wrapper
                .orderByAsc("CASE WHEN id = " + SHOWCASE_ERROR_RECORD_ID + " THEN 0 ELSE 1 END")
                .orderByDesc("create_time", "id");
    }

    @Override
    public ErrorTradeResponse getErrorTradeDetail(Long errorId) {
        ErrorTradeRecord record = getRequiredRecord(errorId);
        return toResponse(record, true);
    }

    @Override
    public List<ErrorTradeCandidateResponse> listCandidates(Long errorId) {
        return loadCandidates(getRequiredRecord(errorId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ErrorTradeCandidateResponse> refreshCandidates(Long errorId) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, CAN_PLAN, "当前差错状态不能刷新候选基金");
        candidateMapper.delete(new LambdaQueryWrapper<ErrorTradeReplacementCandidate>()
                .eq(ErrorTradeReplacementCandidate::getErrorRecordId, errorId));
        generateCandidates(record);
        addLog(record, "REFRESH_CANDIDATES", record.getHandleStatus(), record.getHandleStatus(),
                "刷新替代基金候选列表", null);
        return loadCandidates(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void selectReplacement(Long errorId, ErrorTradeActionRequest request) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, CAN_PLAN, "当前差错状态不能选择替代基金");
        if (request == null || request.getReplacementFundId() == null) {
            throw new BusinessException(400, "替代基金不能为空");
        }
        if (request.getReplacementFundId().equals(record.getOriginalFundId())) {
            throw new BusinessException(400, "替代基金不能是原基金");
        }
        Fund fund = getRequiredFund(request.getReplacementFundId());
        ValidationResultResponse validation = validateReplacement(record, fund);
        if ("BLOCKED".equals(validation.getStatus())) {
            throw new BusinessException(400, String.join("；", validation.getReasons()));
        }
        String before = record.getHandleStatus();
        record.setReplacementFundId(fund.getId());
        record.setHandleMethod("REPLACE_FUND");
        record.setHandleStatus("REPLACEMENT_SELECTED");
        record.setHandlerId(operatorId());
        record.setHandlerName(operatorName(request));
        record.setHandleOpinion(firstText(request.getOpinion(), "已选择替代基金"));
        errorTradeRecordMapper.updateById(record);
        addLog(record, "SELECT_REPLACEMENT", before, record.getHandleStatus(),
                "选择替代基金：" + fund.getFundName(), request);
    }

    @Override
    public ValidationResultResponse validatePlan(Long errorId, ErrorTradeActionRequest request) {
        ErrorTradeRecord record = getRequiredRecord(errorId);
        var result = validateReplacement(record, retryFund(record, request, retryMethod(record, request)));
        try {
            var left = RetryLedger.checked(record, errorTradeRecordMapper);
            result.getReasons().add("本次累计可补金额 " + left.getRemainingAmount() + " 元" +
                    (left.isShareBased() ? "，剩余可补份额 " + left.getRemainingShare() + " 份" : ""));
            if (left.isActive()) { result.setStatus("BLOCKED"); result.getReasons().add("已有在途补单"); }
            if (left.isComplete()) { result.setStatus("BLOCKED"); result.getReasons().add("该差错已全部补足"); }
        } catch (BusinessException ex) { result.setStatus("BLOCKED"); result.getReasons().add(ex.getMessage()); }
        return result;
    }

    private String retryMethod(ErrorTradeRecord record, ErrorTradeActionRequest request) {
        return upper(firstText(request == null ? null : request.getHandleMethod(),
                request != null && request.getReplacementFundId() != null ? "REPLACE_FUND" : null,
                record.getHandleMethod(), record.getReplacementFundId() == null ? "RETRY_ORIGINAL" : "REPLACE_FUND"));
    }

    private Fund retryFund(ErrorTradeRecord record, ErrorTradeActionRequest request, String method) {
        Long requested = request == null ? null : request.getReplacementFundId();
        if ("REPLACE_FUND".equals(method)) {
            Long replacement = requested == null ? record.getReplacementFundId() : requested;
            if (replacement == null || replacement.equals(record.getOriginalFundId())) {
                throw new BusinessException(400, "请先选择不同于原基金的同类替代基金");
            }
            return getRequiredFund(replacement);
        }
        if (requested != null && !requested.equals(record.getOriginalFundId())) {
            throw new BusinessException(400, "原基金重试或调整金额不能同时更换基金");
        }
        return getRequiredFund(record.getOriginalFundId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRetryOrder(Long errorId, ErrorTradeActionRequest request) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, Set.of("OPEN", "ANALYZING", "REPLACEMENT_SELECTED", "PARTIAL_RESOLVED", "RETRY_ORDER_CREATED", "RESUBMITTED"),
                "当前差错状态不能生成补单");
        String method = retryMethod(record, request);
        if (!Set.of("REPLACE_FUND", "RETRY_ORIGINAL", "ADJUST_AMOUNT").contains(method)) {
            throw new BusinessException(400, "当前处理方式不能生成补单");
        }
        Fund targetFund = retryFund(record, request, method);
        ValidationResultResponse validation = validateReplacement(record, targetFund);
        if ("BLOCKED".equals(validation.getStatus())) {
            throw new BusinessException(400, String.join("；", validation.getReasons()));
        }

        TradeOrder originalOrder = getRequiredOrder(record.getOrderId());
        if ("ERROR_RETRY".equals(originalOrder.getOrderType()) || !record.getAccountId().equals(originalOrder.getWealthAccountId())) {
            throw new BusinessException(409, "请从原始交割的差错记录生成补单");
        }
        TradeOrderItem originalItem = getRequiredItem(record.getOrderDetailId());
        TradeOrder activeRetry = findActiveRetryOrder(record.getId());
        if (activeRetry != null) {
            if (activeRetry.getId().equals(record.getRetryOrderId())) return activeRetry.getId();
            String before = record.getHandleStatus();
            record.setRetryOrderId(activeRetry.getId());
            if (!"RESUBMITTED".equals(before)) {
                record.setHandleMethod(method);
                record.setHandleStatus("RETRY_ORDER_CREATED");
                record.setHandlerName(operatorName(request));
                record.setHandleOpinion(firstText(request == null ? null : request.getOpinion(), "已关联现有差错补单"));
            }
            errorTradeRecordMapper.updateById(record);
            if (!"RETRY_ORDER_CREATED".equals(before) && !"RESUBMITTED".equals(before)) {
                addLog(record, "CREATE_RETRY_ORDER", before, record.getHandleStatus(),
                        "关联现有差错补单：" + activeRetry.getOrderNo(), request);
            }
            return activeRetry.getId();
        }
        RetrySummary remaining = RetryLedger.checked(record, errorTradeRecordMapper);
        if (remaining.isComplete() || remaining.isActive()) {
            throw new BusinessException(400, "该差错已无可补额度或已有在途补单");
        }
        if (remaining.isShareBased() && !targetFund.getId().equals(record.getOriginalFundId())) {
            throw new BusinessException(400, "卖出补单仅能使用原基金的剩余份额");
        }
        var instruction = RetryQuantity.of(remaining, request, targetFund.getLatestNav());
        if (record.getRetryOrderId() != null) {
            TradeOrder prior = getRequiredOrder(record.getRetryOrderId());
            if (!record.getId().equals(prior.getErrorRecordId()) || RetryLedger.ACTIVE.contains(prior.getStatus()))
                throw new BusinessException(409, "前次补单状态不一致");
            // Keep a unique audit key. MyBatis-Plus ignores null fields on updateById.
            prior.setBusinessKey("HISTORY:ER:" + prior.getId());
            if (tradeOrderMapper.updateById(prior) != 1) throw new BusinessException(409, "补单历史已变化，请刷新");
        }

        TradeOrder order = new TradeOrder();
        order.setOrderNo(BusinessNoGenerator.next("ER", countRetryOrderNo()));
        order.setTaskId(originalOrder.getTaskId());
        order.setAccountRebalanceId(originalOrder.getAccountRebalanceId());
        order.setProductId(originalOrder.getProductId());
        order.setWealthAccountId(originalOrder.getWealthAccountId());
        order.setOrderType("ERROR_RETRY");
        order.setSourceType("ERROR_RETRY");
        order.setOriginalOrderId(originalOrder.getId());
        order.setOriginalDeliveryId(record.getSettlementId());
        order.setErrorRecordId(record.getId());
        order.setOriginalFundId(record.getOriginalFundId());
        order.setReplacementFundId(targetFund.getId());
        order.setBusinessKey(errorRetryBusinessKey(record.getId()));
        order.setStatus("CREATED");
        try {
            if (tradeOrderMapper.insert(order) != 1 || order.getId() == null) {
                throw new BusinessException(500, "差错补单生成失败");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "该差错已存在有效补单，请刷新后查看");
        }

        TradeOrderItem item = new TradeOrderItem();
        item.setOrderId(order.getId());
        item.setFundId(targetFund.getId());
        item.setDirection(originalItem.getDirection());
        item.setAmount(instruction.amount());
        item.setShareAmount(instruction.shares());
        item.setStatus("CREATED");
        if (tradeOrderItemMapper.insert(item) != 1 || item.getId() == null) {
            throw new BusinessException(500, "差错补单明细生成失败");
        }

        String before = record.getHandleStatus();
        record.setRetryOrderId(order.getId());
        record.setReplacementFundId(targetFund.getId().equals(record.getOriginalFundId()) ? null : targetFund.getId());
        record.setHandleMethod(method);
        record.setHandleStatus("RETRY_ORDER_CREATED");
        record.setHandlerId(operatorId());
        record.setHandlerName(operatorName(request));
        record.setHandleOpinion(firstText(request == null ? null : request.getOpinion(), "已生成差错补单"));
        errorTradeRecordMapper.updateById(record);
        addLog(record, "CREATE_RETRY_ORDER", before, record.getHandleStatus(),
                "生成差错补单：" + order.getOrderNo(), request);
        return order.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Long resubmitErrorTrade(Long errorId) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, Set.of("OPEN", "ANALYZING", "REPLACEMENT_SELECTED", "PARTIAL_RESOLVED", "RETRY_ORDER_CREATED", "RESUBMITTED"),
                "当前差错状态不能重新下发");
        Long orderId = record.getRetryOrderId();
        if (orderId == null) throw new BusinessException(400, "请先生成并复核补单，再重新下发");
        else {
            TradeOrder linked = getRequiredOrder(orderId);
            if (!errorId.equals(linked.getErrorRecordId()) || !"ERROR_RETRY".equals(linked.getOrderType()))
                throw new BusinessException(409, "差错与补单关联不一致");
        }
        tradeOrderService.submitOrder(orderId);
        return orderId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void analyze(Long errorId, ErrorTradeActionRequest request) {
        updateStatus(errorId, "ANALYZING", "ANALYZE", "开始分析差错原因", false, Set.of("OPEN"), request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void resolve(Long errorId, ErrorTradeActionRequest request) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, Set.of("OPEN", "ANALYZING", "REPLACEMENT_SELECTED", "PARTIAL_RESOLVED", "RETRY_ORDER_CREATED", "RESUBMITTED"),
                "当前差错状态不能标记解决");
        requireOpinion(request, "解决差错必须填写处理意见");

        if (!RetryLedger.checked(record, errorTradeRecordMapper).isComplete()) {
            throw new BusinessException(400, "仍存在剩余失败金额、份额或在途补单，不能标记已解决");
        }
        String before = record.getHandleStatus();
        record.setHandleStatus("RESOLVED");
        syncLegacyTaskStatus(record, "RESOLVED");
        record.setHandleOpinion(firstText(request.getOpinion(), request.getReason()));
        record.setHandlerId(operatorId());
        record.setHandlerName(operatorName(request));
        record.setResolvedAt(LocalDateTime.now());
        errorTradeRecordMapper.updateById(record);
        addLog(record, "RESOLVE", before, record.getHandleStatus(), record.getHandleOpinion(), request);
        TradeOrder order = tradeOrderMapper.selectById(record.getOrderId());
        parentStatusAggregator.refreshForOrder(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ignore(Long errorId, ErrorTradeActionRequest request) {
        updateStatus(errorId, "IGNORED", "IGNORE", null, true,
                Set.of("OPEN", "ANALYZING", "REPLACEMENT_SELECTED"), request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long errorId, ErrorTradeActionRequest request) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, Set.of("OPEN", "ANALYZING", "REPLACEMENT_SELECTED", "PARTIAL_RESOLVED", "RETRY_ORDER_CREATED", "RESUBMITTED"),
                "当前差错状态不能关闭");
        requireOpinion(request, "关闭差错必须填写处理意见");
        if (!RetryLedger.checked(record, errorTradeRecordMapper).isComplete())
            throw new BusinessException(400, "存在在途补单或剩余未成交金额、份额，不能关闭差错");
        String before = record.getHandleStatus();
        record.setHandleStatus("CLOSED");
        record.setHandleOpinion(firstText(request.getOpinion(), request.getReason()));
        record.setHandlerId(operatorId());
        record.setHandlerName(operatorName(request));
        // A verified close is a resolution too; old unverified closes have no resolvedAt.
        record.setClosedAt(LocalDateTime.now());
        record.setResolvedAt(record.getClosedAt());
        syncLegacyTaskStatus(record, "CLOSED");
        errorTradeRecordMapper.updateById(record);
        addLog(record, "CLOSE", before, record.getHandleStatus(), record.getHandleOpinion(), request);
        TradeOrder order = tradeOrderMapper.selectById(record.getOrderId());
        parentStatusAggregator.refreshForOrder(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createRecordForFailedSettlement(TradeOrder order, DeliveryOrder delivery) {
        if (order == null || delivery == null || delivery.getId() == null) {
            return;
        }
        Long existing = errorTradeRecordMapper.selectCount(new LambdaQueryWrapper<ErrorTradeRecord>()
                .eq(ErrorTradeRecord::getSettlementId, delivery.getId())
                .notIn(ErrorTradeRecord::getHandleStatus, List.of("CLOSED", "IGNORED")));
        if (existing != null && existing > 0) {
            return;
        }
        TradeOrderItem item = getRequiredItem(delivery.getOrderItemId());
        ErrorHandlingTask legacyTask = findLegacyTaskByDelivery(delivery.getId());
        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setErrorNo(StringUtils.hasText(legacyTask == null ? null : legacyTask.getErrorTaskNo())
                ? legacyTask.getErrorTaskNo()
                : BusinessNoGenerator.next("ET", countErrorNo()));
        record.setSettlementId(delivery.getId());
        record.setOrderId(order.getId());
        record.setOrderDetailId(item.getId());
        record.setProductId(order.getProductId());
        record.setAccountId(order.getWealthAccountId());
        record.setOriginalFundId(delivery.getFundId());
        record.setErrorType(classifyError(delivery));
        record.setErrorReason(firstText(delivery.getErrorReason(), "交割确认失败，需进入差错处理。"));
        record.setFailedAmount(resolveFailedAmount(item, delivery));
        record.setFailedShare(resolveFailedShare(item, delivery));
        record.setHandleStatus("OPEN");
        errorTradeRecordMapper.insert(record);
        addLog(record, "CREATE", null, "OPEN", "系统自动识别失败交割并创建差错记录", null);
        generateCandidates(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceFund(ErrorReplaceFundRequest request) {
        ErrorHandlingTask errorTask = getRequiredLegacyTask(request.getErrorTaskId());
        ErrorTradeRecord record = findByDelivery(errorTask.getDeliveryOrderId());
        if (record == null) {
            throw new BusinessException(400, "旧差错任务尚未关联差错明细，无法核验原基金类型");
        }
        ErrorTradeActionRequest action = new ErrorTradeActionRequest();
        action.setReplacementFundId(request.getReplacementFundId());
        action.setOperatorName("交易运营员");
        action.setOpinion("通过旧差错入口选择替代基金");
        selectReplacement(record.getId(), action);
        errorTask.setReplacementFundId(request.getReplacementFundId());
        errorTask.setStatus("REPLACED");
        errorHandlingTaskMapper.updateById(errorTask);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Long resubmit(Long errorTaskId) {
        ErrorHandlingTask errorTask = getRequiredLegacyTask(errorTaskId);
        ErrorTradeRecord record = findByDelivery(errorTask.getDeliveryOrderId());
        if (record != null) {
            if (record.getRetryOrderId() == null) createRetryOrder(record.getId(), null);
            Long orderId = resubmitErrorTrade(record.getId());
            errorTask.setStatus("RESUBMITTED");
            errorHandlingTaskMapper.updateById(errorTask);
            return orderId;
        }
        throw new BusinessException(400, "旧差错任务尚未关联新差错记录，请刷新差错数据后重试");
    }

    private void updateStatus(Long errorId, String status, String operation, String defaultContent,
                              boolean opinionRequired, Set<String> allowedStatuses, ErrorTradeActionRequest request) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectByIdForUpdate(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        requireErrorStatus(record, allowedStatuses, "当前差错状态不能执行该操作");
        if ("IGNORED".equals(status) && (record.getRetryOrderId() != null
                || defaultZero(record.getFailedAmount()).signum() != 0 || defaultZero(record.getFailedShare()).signum() != 0)) {
            throw new BusinessException(400, "有失败金额、份额或补单的差错不能忽略，请核对成交后标记解决");
        }
        if (opinionRequired) {
            requireOpinion(request, "处理意见不能为空");
        }
        String before = record.getHandleStatus();
        record.setHandleStatus(status);
        record.setHandlerId(operatorId());
        record.setHandlerName(operatorName(request));
        record.setHandleOpinion(firstText(request == null ? null : request.getOpinion(),
                request == null ? null : request.getReason(), defaultContent));
        errorTradeRecordMapper.updateById(record);
        addLog(record, operation, before, status, record.getHandleOpinion(), request);
    }

    private TradeOrder findActiveRetryOrder(Long errorRecordId) {
        return tradeOrderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getErrorRecordId, errorRecordId)
                .eq(TradeOrder::getOrderType, "ERROR_RETRY")
                .in(TradeOrder::getStatus, RetryLedger.ACTIVE)
                .orderByAsc(TradeOrder::getId)
                .last("LIMIT 1"));
    }

    private String errorRetryBusinessKey(Long errorRecordId) {
        return "ER:" + errorRecordId;
    }

    private void requireErrorStatus(ErrorTradeRecord record, Set<String> allowedStatuses, String message) {
        String status = upper(record.getHandleStatus());
        if (ERROR_TERMINAL_STATUSES.contains(status) || !allowedStatuses.contains(status)) {
            throw new BusinessException(400, message);
        }
    }

    // Use the full category from the fund master, including the subcategory. A missing type is not a match.
    static boolean sameFundType(Fund original, Fund fund) {
        return original != null && fund != null && StringUtils.hasText(original.getFundType())
                && StringUtils.hasText(fund.getFundType())
                && original.getFundType().trim().equalsIgnoreCase(fund.getFundType().trim());
    }

    static boolean withinRisk(Fund original, Fund fund) {
        return original != null && original.getRiskLevel() != null && fund.getRiskLevel() != null
                && fund.getRiskLevel() <= original.getRiskLevel() + 1;
    }

    private boolean eligibleCandidate(Fund original, Fund fund) {
        return sameFundType(original, fund) && !original.getId().equals(fund.getId())
                && Integer.valueOf(1).equals(fund.getStatus()) && withinRisk(original, fund);
    }

    private void generateCandidates(ErrorTradeRecord record) {
        Fund original = fundMapper.selectById(record.getOriginalFundId());
        if (original == null || !StringUtils.hasText(original.getFundType())
                || RetryLedger.read(record, errorTradeRecordMapper).isShareBased()) return;
        List<Fund> sorted = fundMapper.selectList(new LambdaQueryWrapper<Fund>()
                        .ne(Fund::getId, original.getId()).eq(Fund::getStatus, 1))
                .stream().filter(fund -> eligibleCandidate(original, fund))
                .sorted(Comparator.comparingInt((Fund fund) -> Math.abs(fund.getRiskLevel() - original.getRiskLevel()))
                        .thenComparing(Fund::getId))
                .limit(5).toList();
        int index = 0;
        for (Fund fund : sorted) {
            ErrorTradeReplacementCandidate candidate = new ErrorTradeReplacementCandidate();
            candidate.setErrorRecordId(record.getId());
            candidate.setCandidateFundId(fund.getId());
            candidate.setSimilarityScore(score(original, fund, index++));
            candidate.setRiskMatch(true);
            candidate.setTypeMatch(true);
            candidate.setLiquidityScore(BigDecimal.valueOf(85).subtract(BigDecimal.valueOf(index * 3L)));
            candidate.setSelectionReason(reason(original, fund));
            candidate.setRecommended(index <= 3);
            candidateMapper.insert(candidate);
        }
    }

    private List<ErrorTradeCandidateResponse> loadCandidates(ErrorTradeRecord record) {
        Long errorId = record.getId();
        List<ErrorTradeReplacementCandidate> candidates = candidateMapper.selectList(
                new LambdaQueryWrapper<ErrorTradeReplacementCandidate>()
                        .eq(ErrorTradeReplacementCandidate::getErrorRecordId, errorId)
                        .orderByDesc(ErrorTradeReplacementCandidate::getRecommended)
                        .orderByDesc(ErrorTradeReplacementCandidate::getSimilarityScore)
                        .orderByAsc(ErrorTradeReplacementCandidate::getId));
        if (CollectionUtils.isEmpty(candidates)) {
            return List.of();
        }
        List<Long> fundIds = candidates.stream()
                .map(ErrorTradeReplacementCandidate::getCandidateFundId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<Long, Fund> fundMap = batchMap(fundIds, fundMapper::selectBatchIds, Fund::getId);
        Fund original = fundMapper.selectById(record.getOriginalFundId());
        // Cached recommendations (including pre-upgrade rows) are not an eligibility decision.
        fundMap.values().removeIf(fund -> !eligibleCandidate(original, fund));
        if (fundMap.isEmpty()) return List.of();
        fundIds = List.copyOf(fundMap.keySet());
        List<Long> companyIds = fundMap.values().stream()
                .map(Fund::getCompanyId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<Long, FundCompany> companyMap = batchMap(companyIds, fundCompanyMapper::selectBatchIds, FundCompany::getId);
        Map<Long, FundReturn> returnMap = latestReturnMap(fundIds);
        Map<Long, FundRiskMetric> metricMap = latestMetricMap(fundIds);
        return candidates.stream()
                .filter(candidate -> fundMap.containsKey(candidate.getCandidateFundId()))
                .map(candidate -> {
                    Fund fund = fundMap.get(candidate.getCandidateFundId());
                    FundCompany company = fund == null ? null : companyMap.get(fund.getCompanyId());
                    return toCandidateResponse(
                            candidate,
                            fund,
                            company,
                            returnMap.get(candidate.getCandidateFundId()),
                            metricMap.get(candidate.getCandidateFundId()));
                })
                .toList();
    }

    private ErrorTradeCandidateResponse toCandidateResponse(ErrorTradeReplacementCandidate candidate) {
        Fund fund = fundMapper.selectById(candidate.getCandidateFundId());
        FundCompany company = fund == null ? null : fundCompanyMapper.selectById(fund.getCompanyId());
        FundReturn fundReturn = latestReturn(candidate.getCandidateFundId());
        FundRiskMetric metric = latestMetric(candidate.getCandidateFundId());
        return toCandidateResponse(candidate, fund, company, fundReturn, metric);
    }

    private ErrorTradeCandidateResponse toCandidateResponse(ErrorTradeReplacementCandidate candidate,
                                                            Fund fund,
                                                            FundCompany company,
                                                            FundReturn fundReturn,
                                                            FundRiskMetric metric) {
        ErrorTradeCandidateResponse response = new ErrorTradeCandidateResponse();
        response.setCandidateId(candidate.getId());
        response.setFundId(candidate.getCandidateFundId());
        response.setFundCode(fund == null ? null : fund.getFundCode());
        response.setFundName(fund == null ? null : fund.getFundName());
        response.setFundType(fund == null ? null : fund.getFundType());
        response.setRiskLevel(fund == null ? null : fund.getRiskLevel());
        response.setCompanyName(company == null ? "本地基金公司" : company.getCompanyName());
        response.setReturn1y(fundReturn == null ? null : fundReturn.getReturn1y());
        response.setMaxDrawdown(metric == null ? null : metric.getMaxDrawdown());
        response.setSharpeRatio(metric == null ? null : metric.getSharpeRatio());
        response.setFactorScore(candidate.getSimilarityScore());
        response.setPrimaryStyle(fund == null ? null : fund.getFundType());
        response.setSimilarityScore(candidate.getSimilarityScore());
        response.setRiskMatch(candidate.getRiskMatch());
        response.setTypeMatch(candidate.getTypeMatch());
        response.setLiquidityScore(candidate.getLiquidityScore());
        response.setSelectionReason(candidate.getSelectionReason());
        response.setRecommended(candidate.getRecommended());
        response.setCreateTime(candidate.getCreateTime());
        return response;
    }

    private ValidationResultResponse validateReplacement(ErrorTradeRecord record, Fund fund) {
        ValidationResultResponse result = new ValidationResultResponse();
        result.setStatus("PASS");
        if (fund == null) {
            result.setStatus("BLOCKED");
            result.getReasons().add("替代基金不存在");
            return result;
        }
        if (fund.getStatus() == null || fund.getStatus() != 1) {
            result.setStatus("BLOCKED");
            result.getReasons().add("替代基金当前不可交易");
        }
        Fund original = fundMapper.selectById(record.getOriginalFundId());
        if (!fund.getId().equals(record.getOriginalFundId())) {
            if (!sameFundType(original, fund)) {
                result.setStatus("BLOCKED");
                result.getReasons().add("替代基金与原基金类型不一致或类型缺失，只能选择同类基金");
            }
            if (!withinRisk(original, fund)) {
                result.setStatus("BLOCKED");
                result.getReasons().add("替代基金风险等级超出允许范围或风险信息缺失");
            }
        }
        WealthAccount account = wealthAccountMapper.selectById(record.getAccountId());
        if (account == null || !"ACTIVE".equals(account.getStatus())
                || (record.getProductId() != null && !record.getProductId().equals(account.getProductId()))) {
            result.setStatus("BLOCKED");
            result.getReasons().add("财富账户当前不可交易");
        }
        var evidence = RetryLedger.read(record, errorTradeRecordMapper);
        if (evidence.isShareBased() && !fund.getId().equals(record.getOriginalFundId())) {
            result.setStatus("BLOCKED");
            result.getReasons().add("卖出补单仅能使用原基金的剩余份额");
        }
        BigDecimal outstanding = evidence.getRemainingAmount();
        if (outstanding != null && account != null
                && outstanding.compareTo(defaultZero(account.getTotalAsset()).multiply(BigDecimal.valueOf(0.8))) > 0) {
            if (!"BLOCKED".equals(result.getStatus())) {
                result.setStatus("WARNING");
            }
            result.getWarnings().add("本次补单金额占账户资产比例较高，请复核集中度");
        }
        if (result.getReasons().isEmpty() && result.getWarnings().isEmpty()) {
            result.getReasons().add("基金可交易、风险等级和账户状态校验通过");
        }
        return result;
    }

    private List<ErrorTradeResponse> toListResponses(List<ErrorTradeRecord> records) {
        if (CollectionUtils.isEmpty(records)) {
            return List.of();
        }
        Map<Long, DeliveryOrder> deliveryMap = batchMap(
                collectIds(records, ErrorTradeRecord::getSettlementId),
                deliveryOrderMapper::selectBatchIds,
                DeliveryOrder::getId);
        Map<Long, TradeOrder> orderMap = batchMap(
                collectIds(records, ErrorTradeRecord::getOrderId),
                tradeOrderMapper::selectBatchIds,
                TradeOrder::getId);
        Map<Long, TradeOrder> retryOrderMap = batchMap(
                collectIds(records, ErrorTradeRecord::getRetryOrderId),
                tradeOrderMapper::selectBatchIds,
                TradeOrder::getId);
        Map<Long, WealthAccount> accountMap = batchMap(
                collectIds(records, ErrorTradeRecord::getAccountId),
                wealthAccountMapper::selectBatchIds,
                WealthAccount::getId);
        Map<Long, PortfolioProduct> productMap = batchMap(
                collectIds(records, ErrorTradeRecord::getProductId),
                portfolioProductMapper::selectBatchIds,
                PortfolioProduct::getId);
        Map<Long, Fund> originalFundMap = batchMap(
                collectIds(records, ErrorTradeRecord::getOriginalFundId),
                fundMapper::selectBatchIds,
                Fund::getId);
        Map<Long, Fund> replacementFundMap = batchMap(
                collectIds(records, ErrorTradeRecord::getReplacementFundId),
                fundMapper::selectBatchIds,
                Fund::getId);
        Map<Long, ErrorHandlingTask> legacyTaskMap = loadLegacyTaskMap(collectIds(records, ErrorTradeRecord::getSettlementId));

        return records.stream()
                .map(record -> toResponse(
                        record,
                        false,
                        deliveryMap.get(record.getSettlementId()),
                        orderMap.get(record.getOrderId()),
                        retryOrderMap.get(record.getRetryOrderId()),
                        accountMap.get(record.getAccountId()),
                        productMap.get(record.getProductId()),
                        originalFundMap.get(record.getOriginalFundId()),
                        replacementFundMap.get(record.getReplacementFundId()),
                        resolveUnifiedErrorNo(record, legacyTaskMap.get(record.getSettlementId()))))
                .toList();
    }

    private ErrorTradeResponse toResponse(ErrorTradeRecord record, boolean detail) {
        DeliveryOrder delivery = record.getSettlementId() == null ? null : deliveryOrderMapper.selectById(record.getSettlementId());
        TradeOrder order = record.getOrderId() == null ? null : tradeOrderMapper.selectById(record.getOrderId());
        TradeOrder retryOrder = record.getRetryOrderId() == null ? null : tradeOrderMapper.selectById(record.getRetryOrderId());
        WealthAccount account = record.getAccountId() == null ? null : wealthAccountMapper.selectById(record.getAccountId());
        PortfolioProduct product = record.getProductId() == null ? null : portfolioProductMapper.selectById(record.getProductId());
        Fund originalFund = record.getOriginalFundId() == null ? null : fundMapper.selectById(record.getOriginalFundId());
        Fund replacementFund = record.getReplacementFundId() == null ? null : fundMapper.selectById(record.getReplacementFundId());
        return toResponse(record, detail, delivery, order, retryOrder, account, product, originalFund, replacementFund,
                resolveUnifiedErrorNo(record));
    }

    private ErrorTradeResponse toResponse(ErrorTradeRecord record,
                                          boolean detail,
                                          DeliveryOrder delivery,
                                          TradeOrder order,
                                          TradeOrder retryOrder,
                                          WealthAccount account,
                                          PortfolioProduct product,
                                          Fund originalFund,
                                          Fund replacementFund,
                                          String errorNo) {
        ErrorTradeResponse response = new ErrorTradeResponse();
        response.setErrorId(record.getId());
        response.setErrorNo(errorNo);
        response.setSettlementId(record.getSettlementId());
        response.setSettlementNo(delivery == null ? null : delivery.getDeliveryNo());
        response.setOrderId(record.getOrderId());
        response.setOrderNo(order == null ? null : order.getOrderNo());
        response.setOrderDetailId(record.getOrderDetailId());
        response.setTaskId(order == null ? null : order.getTaskId());
        response.setProductId(record.getProductId());
        response.setProductCode(product == null ? null : product.getProductCode());
        response.setProductName(product == null ? null : product.getProductName());
        response.setAccountId(record.getAccountId());
        response.setAccountNo(account == null ? null : account.getAccountNo());
        response.setCustomerNo(account == null ? null : account.getCustomerNo());
        response.setCustomerName(account == null ? null : account.getCustomerName());
        response.setOriginalFundId(record.getOriginalFundId());
        response.setOriginalFundCode(originalFund == null ? null : originalFund.getFundCode());
        response.setOriginalFundName(originalFund == null ? null : originalFund.getFundName());
        response.setOriginalFundType(originalFund == null ? null : originalFund.getFundType());
        response.setOriginalFundRiskLevel(originalFund == null ? null : originalFund.getRiskLevel());
        response.setErrorType(record.getErrorType());
        response.setErrorReason(record.getErrorReason());
        response.setFailedAmount(record.getFailedAmount());
        response.setFailedShare(record.getFailedShare());
        response.setHandleStatus(record.getHandleStatus());
        response.setHandleMethod(record.getHandleMethod());
        response.setReplacementFundId(record.getReplacementFundId());
        response.setReplacementFundCode(replacementFund == null ? null : replacementFund.getFundCode());
        response.setReplacementFundName(replacementFund == null ? null : replacementFund.getFundName());
        response.setRetryOrderId(record.getRetryOrderId());
        response.setRetryOrderNo(retryOrder == null ? null : retryOrder.getOrderNo());
        response.setRetryOrderStatus(retryOrder == null ? null : retryOrder.getStatus());
        response.setHandlerId(record.getHandlerId());
        response.setHandlerName(record.getHandlerName());
        response.setHandleOpinion(record.getHandleOpinion());
        response.setCreateTime(record.getCreateTime());
        response.setUpdateTime(record.getUpdateTime());
        response.setResolvedAt(record.getResolvedAt());
        response.setClosedAt(record.getClosedAt());
        if (detail) {
            response.setRetrySummary(RetryLedger.read(record, errorTradeRecordMapper));
            response.setReplacementFundType(replacementFund == null ? null : replacementFund.getFundType());
            response.setReplacementRiskLevel(replacementFund == null ? null : replacementFund.getRiskLevel());
            response.setCandidates(loadCandidates(record));
            response.setReplacementEligible(eligibleCandidate(originalFund, replacementFund));
            response.setLogs(loadLogs(record.getId()));
            if (record.getRetryOrderId() != null) {
                response.setRetrySettlements(deliveryOrderMapper.selectOrderDeliveryList(record.getRetryOrderId()));
            }
        }
        return response;
    }

    private List<ErrorTradeLogResponse> loadLogs(Long errorId) {
        return errorTradeHandleLogMapper.selectList(new LambdaQueryWrapper<ErrorTradeHandleLog>()
                        .eq(ErrorTradeHandleLog::getErrorRecordId, errorId)
                        .orderByAsc(ErrorTradeHandleLog::getId))
                .stream()
                .map(log -> {
                    ErrorTradeLogResponse response = new ErrorTradeLogResponse();
                    response.setLogId(log.getId());
                    response.setOperationType(log.getOperationType());
                    response.setBeforeStatus(log.getBeforeStatus());
                    response.setAfterStatus(log.getAfterStatus());
                    response.setOriginalFundId(log.getOriginalFundId());
                    response.setReplacementFundId(log.getReplacementFundId());
                    response.setOperationContent(log.getOperationContent());
                    response.setOperatorName(log.getOperatorName());
                    response.setCreateTime(log.getCreateTime());
                    return response;
                })
                .toList();
    }

    private void addLog(ErrorTradeRecord record, String operationType, String beforeStatus,
                        String afterStatus, String content, ErrorTradeActionRequest request) {
        ErrorTradeHandleLog log = new ErrorTradeHandleLog();
        log.setErrorRecordId(record.getId());
        log.setOperationType(operationType);
        log.setBeforeStatus(beforeStatus);
        log.setAfterStatus(afterStatus);
        log.setOriginalFundId(record.getOriginalFundId());
        log.setReplacementFundId(record.getReplacementFundId());
        log.setOperationContent(content);
        log.setOperatorName(operatorName(request));
        errorTradeHandleLogMapper.insert(log);
    }

    private ErrorTradeRecord getRequiredRecord(Long errorId) {
        ErrorTradeRecord record = errorTradeRecordMapper.selectById(errorId);
        if (record == null) {
            throw new BusinessException(404, "差错记录不存在");
        }
        return record;
    }

    private ErrorHandlingTask getRequiredLegacyTask(Long errorTaskId) {
        ErrorHandlingTask errorTask = errorHandlingTaskMapper.selectById(errorTaskId);
        if (errorTask == null) {
            throw new BusinessException(404, "差错任务不存在");
        }
        return errorTask;
    }

    private void syncLegacyTaskStatus(ErrorTradeRecord record, String status) {
        var task = findLegacyTaskByDelivery(record.getSettlementId());
        if (task == null) return;
        task.setStatus(status);
        task.setReplacementFundId(record.getReplacementFundId());
        if (errorHandlingTaskMapper.updateById(task) != 1) throw new BusinessException(409, "差错任务更新失败");
    }

    private ErrorTradeRecord findByDelivery(Long deliveryId) {
        return errorTradeRecordMapper.selectOne(new LambdaQueryWrapper<ErrorTradeRecord>()
                .eq(ErrorTradeRecord::getSettlementId, deliveryId)
                .last("LIMIT 1"));
    }

    private ErrorHandlingTask findLegacyTaskByDelivery(Long deliveryId) {
        if (deliveryId == null) {
            return null;
        }
        return errorHandlingTaskMapper.selectOne(new LambdaQueryWrapper<ErrorHandlingTask>()
                .eq(ErrorHandlingTask::getDeliveryOrderId, deliveryId)
                .orderByDesc(ErrorHandlingTask::getId)
                .last("LIMIT 1"));
    }

    private String resolveUnifiedErrorNo(ErrorTradeRecord record) {
        ErrorHandlingTask legacyTask = findLegacyTaskByDelivery(record.getSettlementId());
        if (legacyTask != null && StringUtils.hasText(legacyTask.getErrorTaskNo())) {
            return legacyTask.getErrorTaskNo();
        }
        return record.getErrorNo();
    }

    private String resolveUnifiedErrorNo(ErrorTradeRecord record, ErrorHandlingTask legacyTask) {
        if (legacyTask != null && StringUtils.hasText(legacyTask.getErrorTaskNo())) {
            return legacyTask.getErrorTaskNo();
        }
        return record.getErrorNo();
    }

    private Map<Long, ErrorHandlingTask> loadLegacyTaskMap(List<Long> deliveryIds) {
        if (CollectionUtils.isEmpty(deliveryIds)) {
            return new HashMap<>();
        }
        List<ErrorHandlingTask> tasks = errorHandlingTaskMapper.selectList(new LambdaQueryWrapper<ErrorHandlingTask>()
                .in(ErrorHandlingTask::getDeliveryOrderId, deliveryIds)
                .orderByDesc(ErrorHandlingTask::getId));
        Map<Long, ErrorHandlingTask> taskMap = new HashMap<>();
        for (ErrorHandlingTask task : tasks) {
            if (task.getDeliveryOrderId() != null) {
                taskMap.putIfAbsent(task.getDeliveryOrderId(), task);
            }
        }
        return taskMap;
    }

    private Map<Long, FundReturn> latestReturnMap(List<Long> fundIds) {
        if (CollectionUtils.isEmpty(fundIds)) {
            return new HashMap<>();
        }
        List<FundReturn> rows = fundReturnMapper.selectList(new LambdaQueryWrapper<FundReturn>()
                .in(FundReturn::getFundId, fundIds)
                .orderByDesc(FundReturn::getReturnDate)
                .orderByDesc(FundReturn::getId));
        Map<Long, FundReturn> result = new HashMap<>();
        for (FundReturn row : rows) {
            if (row.getFundId() != null) {
                result.putIfAbsent(row.getFundId(), row);
            }
        }
        return result;
    }

    private Map<Long, FundRiskMetric> latestMetricMap(List<Long> fundIds) {
        if (CollectionUtils.isEmpty(fundIds)) {
            return new HashMap<>();
        }
        List<FundRiskMetric> rows = fundRiskMetricMapper.selectList(new LambdaQueryWrapper<FundRiskMetric>()
                .in(FundRiskMetric::getFundId, fundIds)
                .orderByDesc(FundRiskMetric::getMetricDate)
                .orderByDesc(FundRiskMetric::getId));
        Map<Long, FundRiskMetric> result = new HashMap<>();
        for (FundRiskMetric row : rows) {
            if (row.getFundId() != null) {
                result.putIfAbsent(row.getFundId(), row);
            }
        }
        return result;
    }

    private List<Long> collectIds(List<ErrorTradeRecord> records, Function<ErrorTradeRecord, Long> getter) {
        if (CollectionUtils.isEmpty(records)) {
            return List.of();
        }
        return records.stream()
                .map(getter)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    private <T> Map<Long, T> batchMap(Collection<Long> ids,
                                      Function<Collection<Long>, List<T>> loader,
                                      Function<T, Long> idGetter) {
        if (CollectionUtils.isEmpty(ids)) {
            return new HashMap<>();
        }
        return loader.apply(ids).stream()
                .filter(item -> idGetter.apply(item) != null)
                .collect(Collectors.toMap(idGetter, Function.identity(), (left, right) -> left));
    }

    private TradeOrder getRequiredOrder(Long orderId) {
        TradeOrder order = tradeOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "交易单不存在");
        }
        return order;
    }

    private TradeOrderItem getRequiredItem(Long itemId) {
        TradeOrderItem item = tradeOrderItemMapper.selectById(itemId);
        if (item == null) {
            throw new BusinessException(404, "交易单明细不存在");
        }
        return item;
    }

    private Fund getRequiredFund(Long fundId) {
        Fund fund = fundMapper.selectById(fundId);
        if (fund == null) {
            throw new BusinessException(404, "基金不存在");
        }
        return fund;
    }

    private FundReturn latestReturn(Long fundId) {
        return fundReturnMapper.selectOne(new LambdaQueryWrapper<FundReturn>()
                .eq(FundReturn::getFundId, fundId)
                .orderByDesc(FundReturn::getReturnDate)
                .orderByDesc(FundReturn::getId)
                .last("LIMIT 1"));
    }

    private FundRiskMetric latestMetric(Long fundId) {
        return fundRiskMetricMapper.selectOne(new LambdaQueryWrapper<FundRiskMetric>()
                .eq(FundRiskMetric::getFundId, fundId)
                .orderByDesc(FundRiskMetric::getMetricDate)
                .orderByDesc(FundRiskMetric::getId)
                .last("LIMIT 1"));
    }

    private String classifyError(DeliveryOrder delivery) {
        String text = String.valueOf(delivery.getErrorReason()).toLowerCase(Locale.ROOT);
        if (text.contains("资金")) return "INSUFFICIENT_BALANCE";
        if (text.contains("份额")) return "INSUFFICIENT_SHARE";
        if (text.contains("暂停")) return "FUND_SUSPENDED";
        if (text.contains("受限")) return "FUND_RESTRICTED";
        if (text.contains("净值")) return "NAV_MISSING";
        if (text.contains("限额")) return "LIMIT_EXCEEDED";
        if ("FAILED".equals(delivery.getResult())) return "CONFIRMATION_FAILED";
        return "OTHER";
    }

    private BigDecimal resolveFailedAmount(TradeOrderItem item, DeliveryOrder delivery) {
        BigDecimal amount = defaultZero(item.getAmount());
        BigDecimal confirmed = defaultZero(delivery.getConfirmedAmount());
        if (("SELL".equals(item.getDirection()) || "REDEEM".equals(item.getDirection())) && defaultZero(item.getShareAmount()).signum()>0)
            return amount.multiply(resolveFailedShare(item,delivery)).divide(item.getShareAmount(),6,RoundingMode.HALF_UP);
        return amount.subtract(confirmed).max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal resolveFailedShare(TradeOrderItem item, DeliveryOrder delivery) {
        BigDecimal share = defaultZero(item.getShareAmount());
        BigDecimal confirmed = defaultZero(delivery.getConfirmedShare());
        return share.subtract(confirmed).max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal score(Fund original, Fund fund, int index) {
        int score = 96 - index * 4;
        score -= Math.abs(defaultInt(original.getRiskLevel()) - defaultInt(fund.getRiskLevel())) * 5;
        return BigDecimal.valueOf(Math.max(60, score)).setScale(2, RoundingMode.HALF_UP);
    }

    private String reason(Fund original, Fund fund) {
        return fund.getRiskLevel() <= original.getRiskLevel()
                ? "基金类型与原基金一致，风险等级相同或更低，适合作为本次差错补单候选。"
                : "基金类型与原基金一致，风险等级略有差异，提交前需复核账户风险承受能力。";
    }

    private boolean matchesKeyword(ErrorTradeResponse response, String keyword) {
        return SearchText.matches(keyword, response.getErrorNo(), response.getSettlementNo(),
                response.getOrderNo(), response.getRetryOrderNo(), response.getProductCode(),
                response.getProductName(), response.getAccountNo(), response.getCustomerNo(),
                response.getCustomerName(), response.getOriginalFundCode(), response.getOriginalFundName(),
                response.getReplacementFundCode(), response.getReplacementFundName(), response.getErrorReason());
    }

    private void requireOpinion(ErrorTradeActionRequest request, String message) {
        if (request == null || !StringUtils.hasText(firstText(request.getOpinion(), request.getReason()))) {
            throw new BusinessException(400, message);
        }
        if (firstText(request.getOpinion(), request.getReason()).length() > 500) throw new BusinessException(400, "处理意见不能超过 500 字");
    }

    private long countErrorNo() {
        String dayPrefix = "ET" + LocalDate.now().format(DAY_FORMATTER);
        ErrorTradeRecord latest = errorTradeRecordMapper.selectOne(new LambdaQueryWrapper<ErrorTradeRecord>()
                .likeRight(ErrorTradeRecord::getErrorNo, dayPrefix)
                .orderByDesc(ErrorTradeRecord::getErrorNo)
                .last("LIMIT 1"));
        ErrorHandlingTask latestLegacy = errorHandlingTaskMapper.selectOne(new LambdaQueryWrapper<ErrorHandlingTask>()
                .likeRight(ErrorHandlingTask::getErrorTaskNo, dayPrefix)
                .orderByDesc(ErrorHandlingTask::getErrorTaskNo)
                .last("LIMIT 1"));
        return Math.max(
                maxSuffix(latest == null ? null : latest.getErrorNo(), dayPrefix),
                maxSuffix(latestLegacy == null ? null : latestLegacy.getErrorTaskNo(), dayPrefix));
    }

    private long countRetryOrderNo() {
        String dayPrefix = "ER" + LocalDate.now().format(DAY_FORMATTER);
        TradeOrder latest = tradeOrderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .likeRight(TradeOrder::getOrderNo, dayPrefix)
                .orderByDesc(TradeOrder::getOrderNo)
                .last("LIMIT 1"));
        return maxSuffix(latest == null ? null : latest.getOrderNo(), dayPrefix);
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

    private Long operatorId() {
        var actor = WorkspaceAccess.operator();
        return actor == null ? null : actor.id();
    }

    private String operatorName(ErrorTradeActionRequest request) {
        if (WorkspaceAccess.operator() != null) return WorkspaceAccess.operator().name();
        return request != null && StringUtils.hasText(request.getOperatorName())
                ? request.getOperatorName().trim()
                : "交易运营员";
    }

    private String upper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : null;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private BigDecimal firstPositive(BigDecimal... values) {
        for (BigDecimal value : values) {
            if (value != null && value.compareTo(BigDecimal.ZERO) > 0) {
                return value;
            }
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int defaultInt(Integer value) {
        return value == null ? 0 : value;
    }

}
