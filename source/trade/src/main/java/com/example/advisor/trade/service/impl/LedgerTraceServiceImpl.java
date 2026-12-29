package com.example.advisor.trade.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.LedgerTraceResponse;
import com.example.advisor.trade.dto.PositionChangeLogQueryRequest;
import com.example.advisor.trade.dto.ReconciliationIssueQueryRequest;
import com.example.advisor.trade.dto.ReconciliationSummaryResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeReconciliationIssue;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.PositionChangeLogMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.TradeReconciliationIssueMapper;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.LedgerTraceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.List;
import java.time.LocalDateTime;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.example.advisor.trade.dto.TraceCoverage;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class LedgerTraceServiceImpl implements LedgerTraceService {

    private static final Set<String> CLOSED_ISSUE_STATUSES = Set.of("RESOLVED", "CLOSED");
    private static final Set<String> CONFIRMED_DELIVERY_RESULTS = Set.of("SUCCESS", "PARTIAL_SUCCESS", "CONFIRMED");
    private static final long SUMMARY_CACHE_TTL_MILLIS = 2_000L;

    private final TradeOrderMapper tradeOrderMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final ErrorTradeRecordMapper errorTradeRecordMapper;
    private final TransactionFlowMapper transactionFlowMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final PositionChangeLogMapper positionChangeLogMapper;
    private final TradeReconciliationIssueMapper issueMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final WealthAccountAssetMapper wealthAccountAssetMapper;
    private final Map<Boolean, CachedSummary> summaryCache = new ConcurrentHashMap<>();

    @Override
    public ReconciliationSummaryResponse getSummary(boolean includeTestData) {
        long now = System.currentTimeMillis();
        CachedSummary cached = summaryCache.get(includeTestData);
        if (cached != null && now - cached.createdAtMillis() < SUMMARY_CACHE_TTL_MILLIS) {
            return cached.response();
        }
        ReconciliationSummaryResponse response = new ReconciliationSummaryResponse();
        response.setOpenIssueCount(countIssues(includeTestData, new LambdaQueryWrapper<TradeReconciliationIssue>()
                .notIn(TradeReconciliationIssue::getStatus, CLOSED_ISSUE_STATUSES)));
        response.setP0IssueCount(countIssues(includeTestData, new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getRiskLevel, "P0")));
        response.setP1IssueCount(countIssues(includeTestData, new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getRiskLevel, "P1")));
        response.setP2IssueCount(countIssues(includeTestData, new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getRiskLevel, "P2")));
        response.setPendingManualEvidenceCount(countIssues(includeTestData, new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getStatus, "PENDING_MANUAL_EVIDENCE")));
        response.setBlockedIssueCount(countIssues(includeTestData, new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getStatus, "BLOCKED")));
        response.setHistoricalMissingFlowCount(transactionFlowMapper.countHistoricalMissingTradeFlows(includeTestData));
        response.setHistoricalMissingFeeCount(feeDetailMapper.countHistoricalMissingTradeFees(includeTestData));
        response.setNewTraceTotalCount(transactionFlowMapper.countNewTraceTotal(includeTestData));
        response.setNewTraceCompleteCount(transactionFlowMapper.countNewTraceComplete(includeTestData));
        response.calculateTraceRate();
        summaryCache.put(includeTestData, new CachedSummary(now, response));
        return response;
    }

    @Override
    public TraceCoverage getCoverage(String accountNo, int pageNo, int pageSize, boolean includeTestData) {
        if (!StringUtils.hasText(accountNo) || pageNo < 1 || pageSize < 1 || pageSize > 200) {
            throw new BusinessException(400, "请指定财富账号和有效分页，每页最多 200 条");
        }
        WealthAccount account = wealthAccountMapper.selectOne(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getAccountNo, accountNo.trim())
                .eq(!includeTestData, WealthAccount::getIsTestData, false));
        if (account == null) {
            throw new BusinessException(404, "未找到可见的财富账户，请核对完整账号");
        }
        Long id = account.getId();
        TraceCoverage coverage = transactionFlowMapper.countCoverage(id, includeTestData);
        coverage.setAccountNo(account.getAccountNo());
        coverage.setPageNo(pageNo);
        coverage.setPageSize(pageSize);
        coverage.setHistoricalMissingFeeCount(feeDetailMapper.countMissingFeesByAccount(id, includeTestData));
        coverage.calculateTraceRate();
        coverage.setRecords(transactionFlowMapper.coverageRows(id, includeTestData, (pageNo - 1L) * pageSize, pageSize));
        return coverage;
    }

    @Override
    public LedgerTraceResponse getTradeTrace(Long tradeOrderId) {
        return getTradeTrace(tradeOrderId, null, null, false);
    }

    @Override
    public LedgerTraceResponse getTradeTrace(Long tradeOrderId, String orderNo, String businessKey, boolean includeTestData) {
        TradeOrder order = resolveTradeOrder(tradeOrderId, orderNo, businessKey);
        LedgerTraceResponse response = new LedgerTraceResponse();
        response.setAccountNo(visibleAccountNo(order.getWealthAccountId(), includeTestData));
        response.setTradeOrder(order);
        response.setDeliveries(deliveryOrderMapper.selectList(new LambdaQueryWrapper<DeliveryOrder>()
                .eq(DeliveryOrder::getOrderId, order.getId())
                .eq(DeliveryOrder::getWealthAccountId, order.getWealthAccountId())
                .orderByAsc(DeliveryOrder::getId)));
        attachVouchers(response);
        LocalDateTime tradeTime = order.getSubmittedAt() != null ? order.getSubmittedAt() : order.getCreatedAt();
        LocalDateTime asOf = response.getDeliveries().stream().map(DeliveryOrder::getConfirmedAt)
                .filter(Objects::nonNull).max(LocalDateTime::compareTo).orElse(tradeTime);
        response.setAssetSnapshots(assetSnapshots(order.getWealthAccountId(), asOf));
        attachErrorAndRetryEvidence(response);
        decorateTrace(response);
        return response;
    }

    @Override
    public LedgerTraceResponse getDeliveryTrace(Long deliveryOrderId) {
        return getDeliveryTrace(deliveryOrderId, null, false);
    }

    @Override
    public LedgerTraceResponse getDeliveryTrace(Long deliveryOrderId, String deliveryNo, boolean includeTestData) {
        DeliveryOrder delivery = resolveDeliveryOrder(deliveryOrderId, deliveryNo);
        String accountNo = visibleAccountNo(delivery.getWealthAccountId(), includeTestData);
        TradeOrder order = delivery.getOrderId() == null ? null : tradeOrderMapper.selectById(delivery.getOrderId());

        LedgerTraceResponse response = new LedgerTraceResponse();
        if (order != null && !Objects.equals(order.getWealthAccountId(), delivery.getWealthAccountId())) {
            throw new BusinessException(409, "交割与原交易所属账户不一致，已阻止关联查询");
        }
        response.setAccountNo(accountNo);
        response.setDeliveryOrder(delivery);
        response.setTradeOrder(order);
        response.setDeliveries(List.of(delivery));
        attachVouchers(response);
        response.setAssetSnapshots(assetSnapshots(delivery.getWealthAccountId(),
                delivery.getConfirmedAt() != null ? delivery.getConfirmedAt() : delivery.getCreatedAt()));
        attachErrorAndRetryEvidence(response);
        decorateTrace(response);
        addDeliveryConsistency(response);
        return response;
    }

    @Override
    public PageResult<PositionChangeLog> searchPositionChanges(Long wealthAccountId, Long fundId, Integer pageNo, Integer pageSize) {
        PositionChangeLogQueryRequest request = new PositionChangeLogQueryRequest();
        request.setWealthAccountId(wealthAccountId);
        request.setFundId(fundId);
        request.setPageNo(normalizePageNo(pageNo));
        request.setPageSize(normalizePageSize(pageSize));
        return searchPositionChanges(request);
    }

    @Override
    public PageResult<PositionChangeLog> searchPositionChanges(PositionChangeLogQueryRequest request) {
        LambdaQueryWrapper<PositionChangeLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.apply(StringUtils.hasText(request.getWealthAccountIdText()),
                "INSTR(CAST(wealth_account_id AS CHAR), TRIM({0})) > 0", request.getWealthAccountIdText());
        wrapper.apply(StringUtils.hasText(request.getFundIdText()),
                "INSTR(CAST(fund_id AS CHAR), TRIM({0})) > 0", request.getFundIdText());
        wrapper.apply(StringUtils.hasText(request.getTradeOrderIdText()),
                "INSTR(CAST(trade_order_id AS CHAR), TRIM({0})) > 0", request.getTradeOrderIdText());
        wrapper.apply(StringUtils.hasText(request.getDeliveryOrderIdText()),
                "INSTR(CAST(delivery_order_id AS CHAR), TRIM({0})) > 0", request.getDeliveryOrderIdText());
        if (request.getWealthAccountId() != null) {
            wrapper.eq(PositionChangeLog::getWealthAccountId, request.getWealthAccountId());
        }
        if (request.getFundId() != null) {
            wrapper.eq(PositionChangeLog::getFundId, request.getFundId());
        }
        if (StringUtils.hasText(request.getSourceType())) {
            wrapper.eq(PositionChangeLog::getSourceType, request.getSourceType().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getTradeOrderId() != null) {
            wrapper.eq(PositionChangeLog::getTradeOrderId, request.getTradeOrderId());
        }
        if (request.getDeliveryOrderId() != null) {
            wrapper.eq(PositionChangeLog::getDeliveryOrderId, request.getDeliveryOrderId());
        }
        if (request.getCreatedFrom() != null) {
            wrapper.ge(PositionChangeLog::getCreatedAt, request.getCreatedFrom());
        }
        if (request.getCreatedTo() != null) {
            wrapper.le(PositionChangeLog::getCreatedAt, request.getCreatedTo());
        }
        if (!request.isIncludeTestData()) {
            wrapper.inSql(PositionChangeLog::getWealthAccountId, "SELECT id FROM wealth_account WHERE is_test_data = 0");
        }
        wrapper.orderByDesc(PositionChangeLog::getCreatedAt).orderByDesc(PositionChangeLog::getId);
        Page<PositionChangeLog> page = positionChangeLogMapper.selectPage(new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<TradeReconciliationIssue> searchIssues(String status, String riskLevel, Integer pageNo, Integer pageSize) {
        ReconciliationIssueQueryRequest request = new ReconciliationIssueQueryRequest();
        request.setStatus(status);
        request.setRiskLevel(riskLevel);
        request.setPageNo(normalizePageNo(pageNo));
        request.setPageSize(normalizePageSize(pageSize));
        return searchIssues(request);
    }

    @Override
    public PageResult<TradeReconciliationIssue> searchIssues(ReconciliationIssueQueryRequest request) {
        LambdaQueryWrapper<TradeReconciliationIssue> wrapper = new LambdaQueryWrapper<>();
        wrapper.apply(StringUtils.hasText(request.getWealthAccountIdText()),
                "INSTR(CAST(wealth_account_id AS CHAR), TRIM({0})) > 0", request.getWealthAccountIdText());
        wrapper.apply(StringUtils.hasText(request.getSourceTradeOrderIdText()),
                "INSTR(CAST(source_trade_order_id AS CHAR), TRIM({0})) > 0", request.getSourceTradeOrderIdText());
        wrapper.apply(StringUtils.hasText(request.getSourceDeliveryOrderIdText()),
                "INSTR(CAST(source_delivery_order_id AS CHAR), TRIM({0})) > 0", request.getSourceDeliveryOrderIdText());
        if (StringUtils.hasText(request.getIssueCode())) {
            wrapper.like(TradeReconciliationIssue::getIssueCode, SearchText.likeLiteral(request.getIssueCode()));
        }
        if (StringUtils.hasText(request.getIssueType())) {
            wrapper.eq(TradeReconciliationIssue::getIssueType, request.getIssueType().trim().toUpperCase(Locale.ROOT));
        }
        if (StringUtils.hasText(request.getStatus())) {
            wrapper.eq(TradeReconciliationIssue::getStatus, request.getStatus().trim().toUpperCase(Locale.ROOT));
        }
        if (StringUtils.hasText(request.getRiskLevel())) {
            wrapper.eq(TradeReconciliationIssue::getRiskLevel, request.getRiskLevel().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getWealthAccountId() != null) {
            wrapper.eq(TradeReconciliationIssue::getWealthAccountId, request.getWealthAccountId());
        }
        if (request.getSourceTradeOrderId() != null) {
            wrapper.eq(TradeReconciliationIssue::getSourceTradeOrderId, request.getSourceTradeOrderId());
        }
        if (request.getSourceDeliveryOrderId() != null) {
            wrapper.eq(TradeReconciliationIssue::getSourceDeliveryOrderId, request.getSourceDeliveryOrderId());
        }
        if (request.getDiscoveredFrom() != null && request.getDiscoveredTo() != null
                && request.getDiscoveredFrom().isAfter(request.getDiscoveredTo())) {
            throw new BusinessException(400, "发现时间起点不能晚于终点");
        }
        if (request.getDiscoveredFrom() != null) {
            wrapper.ge(TradeReconciliationIssue::getDiscoveredAt, request.getDiscoveredFrom());
        }
        if (request.getDiscoveredTo() != null) {
            wrapper.le(TradeReconciliationIssue::getDiscoveredAt, request.getDiscoveredTo());
        }
        applyIssueVisibility(wrapper, request.isIncludeTestData());
        wrapper.orderByAsc(TradeReconciliationIssue::getRiskLevel)
                .orderByDesc(TradeReconciliationIssue::getDiscoveredAt)
                .orderByDesc(TradeReconciliationIssue::getId);
        Page<TradeReconciliationIssue> page = issueMapper.selectPage(new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        labelIssues(page.getRecords());
        return toPageResult(page);
    }

    @Override
    public TradeReconciliationIssue getIssue(String issueCode) {
        return getIssue(issueCode, false);
    }

    @Override
    public TradeReconciliationIssue getIssue(String issueCode, boolean includeTestData) {
        if (!StringUtils.hasText(issueCode)) {
            throw new BusinessException(400, "异常编号不能为空");
        }
        TradeReconciliationIssue issue = issueMapper.selectOne(new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getIssueCode, issueCode.trim().toUpperCase(Locale.ROOT))
                .last("LIMIT 1"));
        if (issue == null || (!includeTestData && isTestAccount(issue.getWealthAccountId()))) {
            throw new BusinessException(404, "对账异常不存在");
        }
        labelIssues(List.of(issue));
        return issue;
    }

    private void labelIssues(List<TradeReconciliationIssue> rows) {
        if (rows.isEmpty()) return;
        List<Long> accounts = rows.stream().map(TradeReconciliationIssue::getWealthAccountId).filter(Objects::nonNull).distinct().toList();
        List<Long> orders = rows.stream().map(TradeReconciliationIssue::getSourceTradeOrderId).filter(Objects::nonNull).distinct().toList();
        List<Long> deliveries = rows.stream().map(TradeReconciliationIssue::getSourceDeliveryOrderId).filter(Objects::nonNull).distinct().toList();
        Map<Long, WealthAccount> a = accounts.isEmpty() ? new java.util.HashMap<>() : wealthAccountMapper.selectBatchIds(accounts)
                .stream().collect(Collectors.toMap(WealthAccount::getId, Function.identity()));
        Map<Long, TradeOrder> t = orders.isEmpty() ? new java.util.HashMap<>() : tradeOrderMapper.selectBatchIds(orders)
                .stream().collect(Collectors.toMap(TradeOrder::getId, Function.identity()));
        Map<Long, DeliveryOrder> d = deliveries.isEmpty() ? new java.util.HashMap<>() : deliveryOrderMapper.selectBatchIds(deliveries)
                .stream().collect(Collectors.toMap(DeliveryOrder::getId, Function.identity()));
        for (TradeReconciliationIssue issue : rows) {
            Long id = issue.getWealthAccountId();
            WealthAccount account = a.get(id);
            TradeOrder order = t.get(issue.getSourceTradeOrderId());
            DeliveryOrder delivery = d.get(issue.getSourceDeliveryOrderId());
            if (account != null) issue.setAccountNo(account.getAccountNo());
            if (order != null && Objects.equals(id, order.getWealthAccountId())) issue.setOrderNo(order.getOrderNo());
            if (delivery != null && Objects.equals(id, delivery.getWealthAccountId())) issue.setDeliveryNo(delivery.getDeliveryNo());
        }
    }

    private TradeOrder resolveTradeOrder(Long tradeOrderId, String orderNo, String businessKey) {
        if (tradeOrderId != null) {
            TradeOrder order = tradeOrderMapper.selectById(tradeOrderId);
            if (order == null) {
                throw new BusinessException(404, "交易单不存在");
            }
            return order;
        }
        LambdaQueryWrapper<TradeOrder> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(orderNo)) {
            wrapper.eq(TradeOrder::getOrderNo, orderNo.trim());
        } else if (StringUtils.hasText(businessKey)) {
            wrapper.eq(TradeOrder::getBusinessKey, businessKey.trim());
        } else {
            throw new BusinessException(400, "交易单 ID、交易单号或业务键至少填写一项");
        }
        TradeOrder order = tradeOrderMapper.selectOne(wrapper.orderByDesc(TradeOrder::getId).last("LIMIT 1"));
        if (order == null) {
            throw new BusinessException(404, "交易单不存在");
        }
        return order;
    }

    private DeliveryOrder resolveDeliveryOrder(Long deliveryOrderId, String deliveryNo) {
        if (deliveryOrderId != null) {
            DeliveryOrder delivery = deliveryOrderMapper.selectById(deliveryOrderId);
            if (delivery == null) {
                throw new BusinessException(404, "交割单不存在");
            }
            return delivery;
        }
        if (!StringUtils.hasText(deliveryNo)) {
            throw new BusinessException(400, "交割单 ID 或交割单号至少填写一项");
        }
        DeliveryOrder delivery = deliveryOrderMapper.selectOne(new LambdaQueryWrapper<DeliveryOrder>()
                .eq(DeliveryOrder::getDeliveryNo, deliveryNo.trim())
                .orderByDesc(DeliveryOrder::getId)
                .last("LIMIT 1"));
        if (delivery == null) {
            throw new BusinessException(404, "交割单不存在");
        }
        return delivery;
    }

    // A business key alone cannot identify one execution. Explicit foreign keys must agree.
    private <T> LambdaQueryWrapper<T> voucherScope(LedgerTraceResponse trace, SFunction<T, Long> account,
                                                   SFunction<T, Long> trade, SFunction<T, Long> settlement) {
        DeliveryOrder delivery = trace.getDeliveryOrder();
        LambdaQueryWrapper<T> query = new LambdaQueryWrapper<>();
        if (delivery != null) {
            query.eq(account, delivery.getWealthAccountId()).eq(settlement, delivery.getId());
            if (delivery.getOrderId() != null) {
                query.and(q -> q.isNull(trade).or().eq(trade, delivery.getOrderId()));
            }
            return query;
        }
        TradeOrder order = trace.getTradeOrder();
        List<Long> ids = trace.getDeliveries().stream().map(DeliveryOrder::getId).toList();
        query.eq(account, order.getWealthAccountId());
        if (ids.isEmpty()) {
            return query.eq(trade, order.getId()).isNull(settlement);
        }
        return query.and(q -> q.eq(trade, order.getId()).isNull(settlement)
                .or().in(settlement, ids).and(t -> t.isNull(trade).or().eq(trade, order.getId())));
    }

    private void attachVouchers(LedgerTraceResponse trace) {
        trace.setTransactionFlows(transactionFlowMapper.selectList(voucherScope(trace, TransactionFlow::getAccountId,
                TransactionFlow::getTradeOrderId, TransactionFlow::getDeliveryOrderId).orderByAsc(TransactionFlow::getId)));
        trace.setFees(feeDetailMapper.selectList(voucherScope(trace, FeeDetail::getAccountId,
                FeeDetail::getTradeOrderId, FeeDetail::getDeliveryOrderId).orderByAsc(FeeDetail::getId)));
        LambdaQueryWrapper<PositionChangeLog> positions = voucherScope(trace, PositionChangeLog::getWealthAccountId,
                PositionChangeLog::getTradeOrderId, PositionChangeLog::getDeliveryOrderId);
        DeliveryOrder delivery = trace.getDeliveryOrder();
        if (delivery != null && delivery.getFundId() != null) {
            positions.eq(PositionChangeLog::getFundId, delivery.getFundId());
        }
        trace.setPositionChanges(positionChangeLogMapper.selectList(positions.orderByAsc(PositionChangeLog::getId)));
    }

    private List<WealthAccountAsset> assetSnapshots(Long accountId, LocalDateTime asOf) {
        if (accountId == null || asOf == null) {
            return List.of();
        }
        return wealthAccountAssetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, accountId)
                .le(WealthAccountAsset::getAssetDate, asOf.toLocalDate())
                .orderByDesc(WealthAccountAsset::getAssetDate)
                .orderByDesc(WealthAccountAsset::getId)
                .last("LIMIT 5"));
    }

    private void attachErrorAndRetryEvidence(LedgerTraceResponse response) {
        List<ErrorTradeRecord> errors = loadErrorRecords(response);
        response.setErrorRecords(errors);
        response.setRetrySummaries(errors.stream().map(e -> RetryLedger.read(e, errorTradeRecordMapper)).toList());
        attachOriginalTradeFromErrors(response, errors);
        response.setRetryOrders(loadRetryOrders(response, errors));
    }

    private void attachOriginalTradeFromErrors(LedgerTraceResponse response, List<ErrorTradeRecord> errors) {
        if (response.getTradeOrder() != null || CollectionUtils.isEmpty(errors)) {
            return;
        }
        errors.stream()
                .map(ErrorTradeRecord::getOrderId)
                .filter(id -> id != null)
                .distinct()
                .map(tradeOrderMapper::selectById)
                .filter(Objects::nonNull)
                .filter(t -> Objects.equals(t.getWealthAccountId(), response.getDeliveryOrder().getWealthAccountId()))
                .findFirst()
                .ifPresent(response::setTradeOrder);
    }

    private List<ErrorTradeRecord> loadErrorRecords(LedgerTraceResponse response) {
        TradeOrder order = response.getTradeOrder();
        DeliveryOrder delivery = response.getDeliveryOrder();
        List<Long> deliveryIds = response.getDeliveries().stream()
                .map(DeliveryOrder::getId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        boolean hasOrder = delivery == null && order != null && order.getId() != null;
        boolean hasErrorRecord = order != null && order.getErrorRecordId() != null;
        boolean hasDelivery = delivery != null && delivery.getId() != null;
        if (!hasOrder && !hasErrorRecord && !hasDelivery && deliveryIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<ErrorTradeRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ErrorTradeRecord::getAccountId, delivery == null ? order.getWealthAccountId() : delivery.getWealthAccountId());
        wrapper.and(query -> {
            boolean added = false;
            if (hasErrorRecord) {
                query.eq(ErrorTradeRecord::getId, order.getErrorRecordId());
                added = true;
            }
            if (hasOrder) {
                if (added) {
                    query.or();
                }
                query.eq(ErrorTradeRecord::getOrderId, order.getId());
                added = true;
            }
            if (hasDelivery) {
                if (added) {
                    query.or();
                }
                query.eq(ErrorTradeRecord::getSettlementId, delivery.getId());
                added = true;
            }
            if (!deliveryIds.isEmpty()) {
                if (added) {
                    query.or();
                }
                query.in(ErrorTradeRecord::getSettlementId, deliveryIds);
            }
        });
        return errorTradeRecordMapper.selectList(wrapper.orderByAsc(ErrorTradeRecord::getId));
    }

    private List<TradeOrder> loadRetryOrders(LedgerTraceResponse response, List<ErrorTradeRecord> errors) {
        TradeOrder order = response.getTradeOrder();
        List<Long> retryOrderIds = errors.stream()
                .map(ErrorTradeRecord::getRetryOrderId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        List<Long> errorIds = errors.stream()
                .map(ErrorTradeRecord::getId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        boolean hasOriginalOrder = response.getDeliveryOrder() == null && order != null && order.getId() != null && !"ERROR_RETRY".equals(upper(order.getOrderType()));
        boolean hasRetrySelf = order != null && order.getId() != null && "ERROR_RETRY".equals(upper(order.getOrderType()));
        if (retryOrderIds.isEmpty() && errorIds.isEmpty() && !hasOriginalOrder && !hasRetrySelf) {
            return List.of();
        }
        LambdaQueryWrapper<TradeOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeOrder::getWealthAccountId, order != null ? order.getWealthAccountId()
                : response.getDeliveryOrder().getWealthAccountId());
        wrapper.and(query -> {
            boolean added = false;
            if (!retryOrderIds.isEmpty()) {
                query.in(TradeOrder::getId, retryOrderIds);
                added = true;
            }
            if (!errorIds.isEmpty()) {
                if (added) {
                    query.or();
                }
                query.in(TradeOrder::getErrorRecordId, errorIds);
                added = true;
            }
            if (hasOriginalOrder) {
                if (added) {
                    query.or();
                }
                query.eq(TradeOrder::getOriginalOrderId, order.getId());
                added = true;
            }
            if (hasRetrySelf) {
                if (added) {
                    query.or();
                }
                query.eq(TradeOrder::getId, order.getId());
            }
        });
        return tradeOrderMapper.selectList(wrapper.orderByAsc(TradeOrder::getId));
    }

    private void decorateTrace(LedgerTraceResponse response) {
        boolean historical = response.getTradeOrder() != null && !StringUtils.hasText(response.getTradeOrder().getBusinessKey());
        response.getChainNodes().add(chainNode("TRADE_ORDER", "交易单", response.getTradeOrder() == null ? "MISSING" : "COMPLETE",
                response.getTradeOrder() == null ? "未找到交易单" : "已找到交易单"));
        response.getChainNodes().add(chainNode("DELIVERY_ORDER", "交割单", nodeStatus(response.getDeliveries(), historical),
                CollectionUtils.isEmpty(response.getDeliveries()) ? "未找到关联交割单" : "已找到关联交割单"));
        response.getChainNodes().add(chainNode("POSITION_CHANGE", "持仓变更日志", nodeStatus(response.getPositionChanges(), historical),
                CollectionUtils.isEmpty(response.getPositionChanges()) ? "未找到持仓变更日志" : "已找到持仓变更日志"));
        response.getChainNodes().add(chainNode("TRANSACTION_FLOW", "资金流水", nodeStatus(response.getTransactionFlows(), historical),
                CollectionUtils.isEmpty(response.getTransactionFlows()) ? "未找到关联资金流水" : "已找到关联资金流水"));
        response.getChainNodes().add(chainNode("FEE_DETAIL", "费用记录",
                CollectionUtils.isEmpty(response.getFees()) ? "NOT_APPLICABLE" : "COMPLETE",
                CollectionUtils.isEmpty(response.getFees()) ? "本链路暂无费用记录" : "已找到费用记录"));
        response.getChainNodes().add(chainNode("ERROR_TRADE_RECORD", "差错记录",
                CollectionUtils.isEmpty(response.getErrorRecords()) ? "NOT_APPLICABLE" : "COMPLETE",
                CollectionUtils.isEmpty(response.getErrorRecords()) ? "未登记差错记录" : "已找到差错处理记录"));
        response.getChainNodes().add(chainNode("RETRY_ORDER", "补单交易单",
                CollectionUtils.isEmpty(response.getRetryOrders()) ? "NOT_APPLICABLE" : "COMPLETE",
                CollectionUtils.isEmpty(response.getRetryOrders()) ? (response.getErrorRecords().isEmpty() ? "无差错记录，无需补单" : "暂无补单交易单") : "已找到补单交易单"));
        response.getChainNodes().add(chainNode("ASSET_SNAPSHOT", "账户资产快照", nodeStatus(response.getAssetSnapshots(), false),
                CollectionUtils.isEmpty(response.getAssetSnapshots()) ? "未找到资产快照" : "已找到资产快照"));
    }

    private String nodeStatus(List<?> rows, boolean historical) {
        if (!CollectionUtils.isEmpty(rows)) {
            return "COMPLETE";
        }
        return historical ? "HISTORICAL_UNTRACEABLE" : "MISSING";
    }

    private LedgerTraceResponse.ChainNode chainNode(String key, String name, String status, String message) {
        LedgerTraceResponse.ChainNode node = new LedgerTraceResponse.ChainNode();
        node.setNodeKey(key);
        node.setNodeName(name);
        node.setStatus(status);
        node.setStatusText(switch (status) {
            case "COMPLETE" -> "完整";
            case "MISSING" -> "缺失";
            case "NOT_APPLICABLE" -> "不适用";
            case "HISTORICAL_UNTRACEABLE" -> "历史数据无法追溯";
            default -> "待确认";
        });
        node.setMessage(message);
        return node;
    }

    private void addDeliveryConsistency(LedgerTraceResponse response) {
        DeliveryOrder delivery = response.getDeliveryOrder();
        if (delivery == null) {
            return;
        }
        String result = upper(delivery.getResult());
        boolean hasPosition = !CollectionUtils.isEmpty(response.getPositionChanges());

        boolean hasSuccessfulFlow = response.getTransactionFlows().stream()
                .anyMatch(flow -> "SUCCESS".equals(upper(flow.getStatus())));
        if (CONFIRMED_DELIVERY_RESULTS.contains(result) && !hasPosition) {
            response.getConsistencyMessages().add("交割成功，但未找到持仓变更日志");
        }
        if ("FAILED".equals(result) && hasSuccessfulFlow) {
            response.getConsistencyMessages().add("交割失败，但存在成功资金流水");
        }
        if (CONFIRMED_DELIVERY_RESULTS.contains(result) && !hasSuccessfulFlow) {
            response.getConsistencyMessages().add("交割成功，但未找到成功资金流水");
        }
        if (response.getTradeOrder() == null) {
            response.getConsistencyMessages().add("未找到原交易单");
        } else if (CONFIRMED_DELIVERY_RESULTS.contains(result) && hasPosition && hasSuccessfulFlow) {
            response.getConsistencyMessages().add("交割已确认，账务链路完整");
        }
        Long issueCount = issueMapper.selectCount(new LambdaQueryWrapper<TradeReconciliationIssue>()
                .eq(TradeReconciliationIssue::getSourceDeliveryOrderId, delivery.getId()));
        if (issueCount != null && issueCount > 0) {
            response.getConsistencyMessages().add("该交割存在对账异常登记");
        }
        if (response.getConsistencyMessages().isEmpty()) {
            response.getConsistencyMessages().add("当前交割未发现只读一致性风险");
        }
    }

    private long countIssues(boolean includeTestData, LambdaQueryWrapper<TradeReconciliationIssue> wrapper) {
        applyIssueVisibility(wrapper, includeTestData);
        Long count = issueMapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    private void applyIssueVisibility(LambdaQueryWrapper<TradeReconciliationIssue> wrapper, boolean includeTestData) {
        if (!includeTestData) {
            wrapper.and(query -> query.isNull(TradeReconciliationIssue::getWealthAccountId)
                    .or()
                    .inSql(TradeReconciliationIssue::getWealthAccountId,
                            "SELECT id FROM wealth_account WHERE is_test_data = 0"));
        }
    }

    private String visibleAccountNo(Long accountId, boolean includeTestData) {
        WealthAccount account = accountId == null ? null : wealthAccountMapper.selectById(accountId);
        if (account == null || (!includeTestData && Boolean.TRUE.equals(account.getIsTestData()))) {
            throw new BusinessException(404, "未找到可见的财富账户");
        }
        return account.getAccountNo();
    }

    private boolean isTestAccount(Long accountId) {
        if (accountId == null) {
            return false;
        }
        WealthAccount account = wealthAccountMapper.selectById(accountId);
        return account != null && Boolean.TRUE.equals(account.getIsTestData());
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

    private String upper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : "";
    }

    private record CachedSummary(long createdAtMillis, ReconciliationSummaryResponse response) {
    }
}
