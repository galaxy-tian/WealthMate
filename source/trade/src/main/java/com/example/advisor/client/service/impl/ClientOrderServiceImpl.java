package com.example.advisor.client.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientOrderDetailResponse;
import com.example.advisor.client.dto.ClientOrderListResponse;
import com.example.advisor.client.dto.ClientOrderQueryRequest;
import com.example.advisor.client.dto.ClientOrderSummaryResponse;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.client.service.ClientOrderService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.TradeOrderItemResponse;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClientOrderServiceImpl implements ClientOrderService {

    private static final Set<String> PROCESSING_STATUS = Set.of("CREATED", "PENDING_APPROVAL", "SUBMITTED", "PROCESSING", "EXECUTING", "PARTIAL_CONFIRMED");
    private static final Set<String> CONFIRMED_STATUS = Set.of("CONFIRMED", "SUCCESS", "COMPLETED");
    private static final Set<String> ABNORMAL_STATUS = Set.of("FAILED", "REJECTED", "CANCELLED", "CANCELED");

    private final ClientIdentityResolver clientIdentityResolver;
    private final com.example.advisor.trade.service.impl.TradeCalendar calendar;
    private final WealthAccountMapper wealthAccountMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final PortfolioProductMapper productMapper;
    private final FundMapper fundMapper;

    @Override
    public PageResult<ClientOrderListResponse> list(String authorization, ClientOrderQueryRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        long pageNo = Math.max(1, request.resolvedPage());
        long pageSize = request.resolvedSize();
        long total = safeCount(tradeOrderMapper.countClientOrderSummaries(client.getCustomerId(), request));
        long offset = (pageNo - 1) * pageSize;
        List<ClientOrderListResponse> records = total == 0
                ? List.of()
                : tradeOrderMapper.selectClientOrderSummaryPage(client.getCustomerId(), request, offset, pageSize);
        records.forEach(this::fillListLabels);
        return PageResult.<ClientOrderListResponse>builder()
                .records(records)
                .total(total)
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
    }

    @Override
    public ClientOrderSummaryResponse summary(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<TradeOrder> orders = filteredOrders(clientAccounts(client.getCustomerId()), new ClientOrderQueryRequest());
        return ClientOrderSummaryResponse.builder()
                .total(orders.size())
                .processing(orders.stream().filter(item -> PROCESSING_STATUS.contains(normalize(item.getStatus()))).count())
                .confirmed(orders.stream().filter(item -> CONFIRMED_STATUS.contains(normalize(item.getStatus()))).count())
                .abnormal(orders.stream().filter(item -> ABNORMAL_STATUS.contains(normalize(item.getStatus()))).count())
                .build();
    }

    @Override
    public ClientOrderDetailResponse detail(String authorization, Long orderId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        TradeOrder order = tradeOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "委托不存在或无权查看");
        }
        WealthAccount account = wealthAccountMapper.selectById(order.getWealthAccountId());
        if (account == null
                || !Objects.equals(account.getCustomerId(), client.getCustomerId())
                || Boolean.TRUE.equals(account.getIsTestData())) {
            throw new BusinessException(404, "委托不存在或无权查看");
        }
        PortfolioProduct product = productMapper.selectById(order.getProductId());
        List<TradeOrderItemResponse> items = tradeOrderItemMapper.selectOrderItemList(order.getId());
        List<DeliveryOrderResponse> deliveries = deliveryOrderMapper.selectOrderDeliveryList(order.getId());
        List<FeeDetail> fees = orderFees(order);

        ClientOrderDetailResponse response = new ClientOrderDetailResponse();
        response.setCancellable(("CLIENT_PURCHASE".equals(order.getSourceType()) || "CLIENT_REDEMPTION".equals(order.getSourceType()))
                && ("SUBMITTED".equals(order.getStatus()) || "CREATED".equals(order.getStatus())));
        response.setSchedule(calendar.status(orderId));
        response.setFunding(funding.summary(orderId));
        fillOverview(response.getOverview(), order, product, items, deliveries, fees);
        fillProduct(response.getProduct(), product);
        fillTradeOrder(response.getTradeOrder(), order, items);
        response.setFundTrades(items.stream().map(item -> toFundTrade(item, deliveries, fees)).toList());
        response.setDeliveries(deliveries.stream().map(delivery -> toDelivery(delivery, fees)).toList());
        response.setFees(fees.stream().map(this::toDetailFee).toList());
        response.setTimeline(buildTimeline(order, deliveries, fees));
        response.setFailureReason(resolveFailureReason(order, deliveries));
        response.setRelatedErrorOrders(relatedErrorOrders(order.getId()).stream().filter(it -> account.getId().equals(it.getWealthAccountId())).map(this::toRelatedOrder).toList());
        return response;
    }

    private final com.example.advisor.trade.service.impl.TradeFunding funding;

    private List<WealthAccount> clientAccounts(Long customerId) {
        return wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, customerId)
                .eq(WealthAccount::getIsTestData, false)
                .orderByAsc(WealthAccount::getId));
    }

    private List<TradeOrder> filteredOrders(List<WealthAccount> accounts, ClientOrderQueryRequest request) {
        if (accounts.isEmpty()) {
            return List.of();
        }
        List<Long> accountIds = accounts.stream().map(WealthAccount::getId).toList();
        Map<Long, PortfolioProduct> products = accounts.stream()
                .map(WealthAccount::getProductId)
                .filter(Objects::nonNull)
                .distinct()
                .map(productMapper::selectById)
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(PortfolioProduct::getId, Function.identity(), (left, right) -> left));
        String keyword = request.getKeyword() == null ? "" : request.getKeyword().trim();
        String requestedStatus = StringUtils.hasText(request.getOrderStatus()) ? request.getOrderStatus() : request.getStatus();
        return tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                        .in(TradeOrder::getWealthAccountId, accountIds)
                        .orderByDesc(TradeOrder::getSubmittedAt)
                        .orderByDesc(TradeOrder::getCreatedAt)
                        .orderByDesc(TradeOrder::getId))
                .stream()
                .filter(order -> !isDirty(order.getOrderNo()))
                .filter(order -> {
                    PortfolioProduct product = products.computeIfAbsent(order.getProductId(), productMapper::selectById);
                    return product != null && !isDirty(product.getProductName()) && !isDirty(product.getProductCode());
                })
                .filter(order -> !StringUtils.hasText(request.getOrderType()) || normalize(order.getOrderType()).equals(normalize(request.getOrderType())))
                .filter(order -> !StringUtils.hasText(requestedStatus) || normalize(order.getStatus()).equals(normalize(requestedStatus)))
                .filter(order -> request.getProductId() == null || Objects.equals(order.getProductId(), request.getProductId()))
                .filter(order -> {
                    LocalDateTime time = eventTime(order);
                    boolean afterStart = request.getStartDate() == null || !time.isBefore(request.getStartDate().atStartOfDay());
                    boolean beforeEnd = request.getEndDate() == null || time.isBefore(request.getEndDate().plusDays(1).atStartOfDay());
                    return afterStart && beforeEnd;
                })
                .filter(order -> {
                    if (!StringUtils.hasText(keyword)) {
                        return true;
                    }
                    PortfolioProduct product = products.get(order.getProductId());
                    return SearchText.matches(keyword, order.getOrderNo(),
                            product == null ? null : product.getProductCode(), product == null ? null : product.getProductName());
                })
                .toList();
    }

    private ClientOrderListResponse toListItem(TradeOrder order) {
        PortfolioProduct product = productMapper.selectById(order.getProductId());
        List<TradeOrderItemResponse> items = tradeOrderItemMapper.selectOrderItemList(order.getId());
        List<DeliveryOrderResponse> deliveries = deliveryOrderMapper.selectOrderDeliveryList(order.getId());
        List<FeeDetail> fees = orderFees(order);
        ClientOrderListResponse response = new ClientOrderListResponse();
        response.setOrderId(order.getId());
        response.setOrderNo(order.getOrderNo());
        response.setOrderType(order.getOrderType());
        response.setOrderTypeLabel(ClientLabelSupport.tradeTypeLabel(order.getOrderType()));
        response.setProductId(order.getProductId());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setApplyAmount(sumItems(items, TradeOrderItemResponse::getAmount));
        response.setApplyShare(order.getClientShares());
        response.setConfirmedAmount(sumDeliveries(deliveries, DeliveryOrderResponse::getConfirmedAmount));
        response.setConfirmedShare(order.getConfirmedProductShares());
        response.setFeeAmount(sumFees(fees));
        response.setStatus(order.getStatus());
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(order.getStatus()));
        response.setApplyTime(eventTime(order));
        response.setConfirmedTime(latestDeliveryTime(deliveries));
        return response;
    }

    private void fillListLabels(ClientOrderListResponse response) {
        response.setOrderTypeLabel(ClientLabelSupport.tradeTypeLabel(response.getOrderType()));
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(response.getStatus()));
        response.setApplyAmount(safe(response.getApplyAmount()));
        response.setConfirmedAmount(safe(response.getConfirmedAmount()));
        response.setFeeAmount(safe(response.getFeeAmount()));
    }

    private void fillOverview(ClientOrderDetailResponse.OrderOverview target, TradeOrder order, PortfolioProduct product,
                              List<TradeOrderItemResponse> items, List<DeliveryOrderResponse> deliveries, List<FeeDetail> fees) {
        target.setOrderId(order.getId());
        target.setOrderNo(order.getOrderNo());
        target.setOrderType(order.getOrderType());
        target.setOrderTypeLabel(ClientLabelSupport.tradeTypeLabel(order.getOrderType()));
        target.setProductName(product == null ? "投顾组合" : product.getProductName());
        target.setAccountId(order.getWealthAccountId());
        target.setReferenceNav(order.getReferenceNav());
        target.setEstimatedFee(order.getClientFee());
        target.setApplyAmount(order.getClientAmount() == null ? sumItems(items, TradeOrderItemResponse::getAmount) : order.getClientAmount());
        target.setApplyShare(order.getClientShares());
        BigDecimal applyAmount = target.getApplyAmount();
        BigDecimal applyShare = target.getApplyShare();
        BigDecimal confirmedAmount = sumDeliveries(deliveries, DeliveryOrderResponse::getConfirmedAmount);
        BigDecimal confirmedShare = order.getConfirmedProductShares();
        boolean confirmationPending = isConfirmationPending(order, deliveries);
        target.setConfirmedAmount(confirmedAmount);
        target.setConfirmedShare(confirmedShare);
        target.setEstimatedConfirmedAmount(applyAmount);
        target.setEstimatedConfirmedShare(applyShare);
        target.setActualConfirmedAmount(confirmedAmount);
        target.setActualConfirmedShare(confirmedShare);
        target.setConfirmationPending(confirmationPending);
        target.setConfirmationNote(confirmationPending
                ? "待确认时尚未产生实际确认金额和确认份额，确认后系统会自动更新。"
                : "实际确认金额和确认份额以交割确认结果为准。");
        target.setFeeAmount(sumFees(fees));
        if ("REDEEM".equals(order.getOrderType()) && confirmedAmount.signum() > 0 && !confirmationPending) {
            target.setNetProceeds(confirmedAmount.subtract(target.getFeeAmount()));
        }
        target.setStatus(order.getStatus());
        target.setStatusLabel(ClientLabelSupport.orderStatusLabel(order.getStatus()));
        target.setApplyTime(eventTime(order));
        target.setCompletedTime(latestDeliveryTime(deliveries));
        target.setFailureReason(resolveFailureReason(order, deliveries));
    }

    private void fillProduct(ClientOrderDetailResponse.ProductInfo target, PortfolioProduct product) {
        if (product == null) {
            target.setProductName("投顾组合");
            target.setRiskLevelLabel("未评级");
            target.setStatusLabel("未知");
            return;
        }
        target.setProductId(product.getId());
        target.setProductCode(product.getProductCode());
        target.setProductName(product.getProductName());
        target.setRiskLevel(product.getRiskLevel());
        target.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(product.getRiskLevel()));
        target.setStatus(product.getStatus());
        target.setStatusLabel(ClientLabelSupport.orderStatusLabel(product.getStatus()));
    }

    private void fillTradeOrder(ClientOrderDetailResponse.TradeOrderInfo target, TradeOrder order, List<TradeOrderItemResponse> items) {
        target.setTradeOrderId(order.getId());
        target.setTradeOrderNo(order.getOrderNo());
        target.setTradeType(order.getOrderType());
        target.setTradeTypeLabel(ClientLabelSupport.tradeTypeLabel(order.getOrderType()));
        target.setTotalAmount(sumItems(items, TradeOrderItemResponse::getAmount));
        target.setStatus(order.getStatus());
        target.setStatusLabel(ClientLabelSupport.orderStatusLabel(order.getStatus()));
        target.setCreatedTime(order.getCreatedAt());
        target.setSubmittedTime(order.getSubmittedAt());
    }

    private ClientOrderDetailResponse.FundTradeItem toFundTrade(TradeOrderItemResponse item, List<DeliveryOrderResponse> deliveries, List<FeeDetail> fees) {
        List<DeliveryOrderResponse> itemDeliveries = deliveries.stream()
                .filter(delivery -> Objects.equals(delivery.getOrderItemId(), item.getOrderItemId()))
                .toList();
        ClientOrderDetailResponse.FundTradeItem response = new ClientOrderDetailResponse.FundTradeItem();
        Fund fund = fundMapper.selectById(item.getFundId());
        response.setOrderItemId(item.getOrderItemId());
        response.setFundId(item.getFundId());
        response.setFundCode(item.getFundCode());
        response.setFundName(item.getFundName());
        response.setFundType(fund == null ? null : fund.getFundType());
        response.setFundTypeLabel(ClientLabelSupport.fundTypeLabel(response.getFundType()));
        response.setDirection(item.getDirection());
        response.setDirectionLabel(ClientLabelSupport.directionLabel(item.getDirection()));
        response.setApplyAmount(safe(item.getAmount()));
        response.setApplyShare(safe(item.getShareAmount()));
        response.setConfirmedAmount(sumDeliveries(itemDeliveries, DeliveryOrderResponse::getConfirmedAmount));
        response.setConfirmedShare(sumDeliveries(itemDeliveries, DeliveryOrderResponse::getConfirmedShare));
        if (!itemDeliveries.isEmpty()) {
            var d = itemDeliveries.get(0);
            response.setReferenceNav(d.getReferenceNav());
            response.setLatestNav(d.getLatestNav());
            response.setTradeDate(d.getTradeDate());
        }
        response.setConfirmedNav(itemDeliveries.stream().map(DeliveryOrderResponse::getExecutionNav)
                .filter(java.util.Objects::nonNull).findFirst().orElseGet(() -> calcNav(response.getConfirmedAmount(), response.getConfirmedShare())));
        response.setFeeAmount(sumFeesBySettlements(fees, itemDeliveries));
        response.setStatus(item.getStatus());
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(item.getStatus()));
        response.setFailureReason(itemDeliveries.stream().map(DeliveryOrderResponse::getErrorReason).filter(StringUtils::hasText).findFirst().orElse(null));
        return response;
    }

    private ClientOrderDetailResponse.DeliveryResult toDelivery(DeliveryOrderResponse delivery, List<FeeDetail> fees) {
        ClientOrderDetailResponse.DeliveryResult response = new ClientOrderDetailResponse.DeliveryResult();
        BigDecimal confirmedAmount = safe(delivery.getConfirmedAmount());
        BigDecimal confirmedShare = safe(delivery.getConfirmedShare());
        response.setSettlementId(delivery.getDeliveryId());
        response.setSettlementNo(delivery.getDeliveryNo());
        response.setOrderItemId(delivery.getOrderItemId());
        response.setFundName(delivery.getFundName());
        response.setConfirmDate(delivery.getConfirmedAt() == null ? null : delivery.getConfirmedAt().toLocalDate());
        response.setSettlementTime(delivery.getConfirmedAt());
        response.setTradeDate(delivery.getTradeDate());
        response.setReferenceNav(delivery.getReferenceNav());
        response.setLatestNav(delivery.getLatestNav());
        response.setConfirmedNav(delivery.getExecutionNav() != null ? delivery.getExecutionNav() : calcNav(confirmedAmount, confirmedShare));
        response.setConfirmedAmount(confirmedAmount);
        response.setConfirmedShare(confirmedShare);
        response.setFeeAmount(fees.stream()
                .filter(fee -> Objects.equals(fee.getSettlementId(), delivery.getDeliveryId()))
                .map(FeeDetail::getFeeAmount)
                .map(this::safe)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        response.setStatus(delivery.getResult());
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(delivery.getResult()));
        response.setFailureReason(delivery.getErrorReason());
        return response;
    }

    private ClientOrderDetailResponse.FeeItem toDetailFee(FeeDetail fee) {
        ClientOrderDetailResponse.FeeItem response = new ClientOrderDetailResponse.FeeItem();
        response.setFeeId(fee.getId());
        response.setFeeNo(StringUtils.hasText(fee.getFeeNo()) ? fee.getFeeNo() : "FEE" + fee.getId());
        response.setFeeType(fee.getFeeType());
        response.setFeeTypeLabel(ClientLabelSupport.feeTypeLabel(fee.getFeeType()));
        response.setCalculationBase(safe(fee.getCalculationBase()));
        response.setFeeRate(fee.getFeeRate());
        response.setFeeAmount(safe(fee.getFeeAmount()));
        response.setStatus(resolveFeeStatus(fee));
        response.setStatusLabel(ClientLabelSupport.feeStatusLabel(response.getStatus()));
        response.setChargeDate(resolveFeeDate(fee));
        response.setDescription(resolveFeeDescription(fee));
        return response;
    }

    private List<ClientOrderDetailResponse.TimelineItem> buildTimeline(TradeOrder order, List<DeliveryOrderResponse> deliveries, List<FeeDetail> fees) {
        List<ClientOrderDetailResponse.TimelineItem> items = new ArrayList<>();
        addTimeline(items, order.getCreatedAt(), "已创建委托", "客户业务申请已受理", "CREATED");
        addTimeline(items, order.getSubmittedAt(), "已提交", "交易单已提交至执行流程", "SUBMITTED");
        if (!deliveries.isEmpty()) {
            addTimeline(items, order.getSubmittedAt(),
                    "交易单已下发", "基金级交易明细已生成", "PROCESSING");
        }
        deliveries.stream()
                .filter(delivery -> delivery.getConfirmedAt() != null)
                .forEach(delivery -> addTimeline(items, delivery.getConfirmedAt(),
                        ClientLabelSupport.orderStatusLabel(delivery.getResult()),
                        delivery.getFundName() + (StringUtils.hasText(delivery.getErrorReason()) ? "：" + delivery.getErrorReason() : "已返回确认结果"),
                        delivery.getResult()));
        fees.stream()
                .filter(fee -> resolveFeeDate(fee) != null)
                .forEach(fee -> addTimeline(items, fee.getCreateTime() == null ? resolveFeeDate(fee).atStartOfDay() : fee.getCreateTime(),
                        ClientLabelSupport.feeTypeLabel(fee.getFeeType()) + "已记录",
                        resolveFeeDescription(fee),
                        resolveFeeStatus(fee)));
        if (isConfirmationPending(order, deliveries)) {
            LocalDateTime pendingTime = items.stream()
                    .map(ClientOrderDetailResponse.TimelineItem::getTime)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(eventTime(order))
                    .plusSeconds(1);
            addTimeline(items, pendingTime, "待确认", "确认金额和确认份额暂未生成，确认后自动更新", "PENDING_CONFIRMATION");
        }
        return items.stream()
                .filter(item -> item.getTime() != null)
                .sorted(Comparator.comparing(ClientOrderDetailResponse.TimelineItem::getTime))
                .toList();
    }

    private void addTimeline(List<ClientOrderDetailResponse.TimelineItem> items, LocalDateTime time, String title, String description, String status) {
        if (time == null) {
            return;
        }
        ClientOrderDetailResponse.TimelineItem item = new ClientOrderDetailResponse.TimelineItem();
        item.setTime(time);
        item.setTitle(title);
        item.setDescription(description);
        item.setStatus(status);
        items.add(item);
    }

    private boolean isConfirmationPending(TradeOrder order, List<DeliveryOrderResponse> deliveries) {
        return PROCESSING_STATUS.contains(normalize(order.getStatus()))
                && (deliveries.isEmpty() || deliveries.stream().anyMatch(it -> "PENDING".equals(it.getResult())));
    }

    private ClientOrderDetailResponse.RelatedOrder toRelatedOrder(TradeOrder order) {
        ClientOrderDetailResponse.RelatedOrder response = new ClientOrderDetailResponse.RelatedOrder();
        response.setOrderId(order.getId());
        response.setOrderNo(order.getOrderNo());
        response.setOrderTypeLabel(ClientLabelSupport.tradeTypeLabel(order.getOrderType()));
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(order.getStatus()));
        return response;
    }

    private List<TradeOrder> relatedErrorOrders(Long orderId) {
        return tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getOriginalOrderId, orderId)
                .orderByDesc(TradeOrder::getCreatedAt)
                .orderByDesc(TradeOrder::getId));
    }

    private List<FeeDetail> orderFees(TradeOrder order) {
        return feeDetailMapper.selectList(new LambdaQueryWrapper<FeeDetail>()
                .eq(FeeDetail::getAccountId, order.getWealthAccountId())
                .eq(FeeDetail::getProductId, order.getProductId())
                .and(wrapper -> wrapper.eq(FeeDetail::getOrderId, order.getId()).or().eq(FeeDetail::getTradeOrderId, order.getId()))
                .orderByAsc(FeeDetail::getChargeDate)
                .orderByAsc(FeeDetail::getFeeDate)
                .orderByAsc(FeeDetail::getId));
    }

    private String resolveFailureReason(TradeOrder order, List<DeliveryOrderResponse> deliveries) {
        if (StringUtils.hasText(order.getRejectReason())) {
            return order.getRejectReason();
        }
        return deliveries.stream()
                .map(DeliveryOrderResponse::getErrorReason)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
    }

    private LocalDateTime eventTime(TradeOrder order) {
        if (order.getSubmittedAt() != null) {
            return order.getSubmittedAt();
        }
        if (order.getCreatedAt() != null) {
            return order.getCreatedAt();
        }
        return LocalDateTime.MIN;
    }

    private LocalDateTime latestDeliveryTime(List<DeliveryOrderResponse> deliveries) {
        return deliveries.stream()
                .map(DeliveryOrderResponse::getConfirmedAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }

    private BigDecimal calcNav(BigDecimal amount, BigDecimal share) {
        if (amount != null && share != null && share.compareTo(BigDecimal.ZERO) > 0) {
            return amount.divide(share, 6, RoundingMode.HALF_UP);
        }
        return null;
    }

    private BigDecimal sumItems(List<TradeOrderItemResponse> items, Function<TradeOrderItemResponse, BigDecimal> mapper) {
        return items.stream().map(mapper).map(this::safe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumDeliveries(List<DeliveryOrderResponse> deliveries, Function<DeliveryOrderResponse, BigDecimal> mapper) {
        return deliveries.stream().map(mapper).map(this::safe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumFees(List<FeeDetail> fees) {
        return fees.stream().map(FeeDetail::getFeeAmount).map(this::safe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumFeesBySettlements(List<FeeDetail> fees, List<DeliveryOrderResponse> deliveries) {
        Set<Long> settlementIds = deliveries.stream().map(DeliveryOrderResponse::getDeliveryId).collect(Collectors.toSet());
        return fees.stream()
                .filter(fee -> fee.getSettlementId() != null && settlementIds.contains(fee.getSettlementId()))
                .map(FeeDetail::getFeeAmount)
                .map(this::safe)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String resolveFeeStatus(FeeDetail fee) {
        return StringUtils.hasText(fee.getStatus()) ? fee.getStatus() : "UNKNOWN";
    }

    private java.time.LocalDate resolveFeeDate(FeeDetail fee) {
        return fee.getChargeDate() != null ? fee.getChargeDate() : fee.getFeeDate();
    }

    private String resolveFeeDescription(FeeDetail fee) {
        if (StringUtils.hasText(fee.getFeeDescription())) {
            return fee.getFeeDescription();
        }
        return StringUtils.hasText(fee.getRemark()) ? fee.getRemark() : ClientLabelSupport.feeTypeLabel(fee.getFeeType());
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private long safeCount(Long value) {
        return value == null ? 0 : value;
    }

    private String normalize(String value) {
        return ClientLabelSupport.normalize(value);
    }

    private boolean isDirty(String value) {
        String text = value == null ? "" : value.toLowerCase();
        return text.contains("demo") || text.contains("e2e") || text.contains("test")
                || text.contains("playwright") || text.contains("mock") || text.contains("portfolio product")
                || text.contains("random");
    }

    private <T> PageResult<T> page(List<T> records, long pageNo, long pageSize) {
        int from = (int) Math.min(records.size(), Math.max(0, (pageNo - 1) * pageSize));
        int to = (int) Math.min(records.size(), from + pageSize);
        return PageResult.<T>builder()
                .records(records.subList(from, to))
                .total(records.size())
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
    }
}
