package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientFeeItemResponse;
import com.example.advisor.client.dto.ClientFeeQueryRequest;
import com.example.advisor.client.dto.ClientFeeSummaryResponse;
import com.example.advisor.client.service.ClientFeeService;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClientFeeServiceImpl implements ClientFeeService {

    private final ClientIdentityResolver clientIdentityResolver;
    private final WealthAccountMapper wealthAccountMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final PortfolioProductMapper productMapper;
    private final TradeOrderMapper tradeOrderMapper;

    @Override
    public PageResult<ClientFeeItemResponse> list(String authorization, ClientFeeQueryRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<FeeDetail> fees = filteredFees(client.getCustomerId(), request);
        PageResult<FeeDetail> feePage = page(fees, request.resolvedPage(), request.resolvedSize());
        Map<Long, PortfolioProduct> products = productMap(feePage.getRecords());
        Map<Long, TradeOrder> orders = orderMap(feePage.getRecords());
        List<ClientFeeItemResponse> records = feePage.getRecords().stream()
                .map(fee -> toItem(fee, products, orders))
                .toList();
        return PageResult.<ClientFeeItemResponse>builder()
                .records(records)
                .total(feePage.getTotal())
                .pageNo(feePage.getPageNo())
                .pageSize(feePage.getPageSize())
                .build();
    }

    @Override
    public ClientFeeSummaryResponse summary(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        ClientFeeQueryRequest request = new ClientFeeQueryRequest();
        request.setPageSize(200);
        List<FeeDetail> fees = filteredFees(client.getCustomerId(), request);
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate yearStart = today.withDayOfYear(1);

        ClientFeeSummaryResponse response = new ClientFeeSummaryResponse();
        response.setCurrentMonthFee(sum(fees.stream().filter(fee -> feeDate(fee)!=null && !feeDate(fee).isBefore(monthStart)).toList()));
        response.setCurrentYearFee(sum(fees.stream().filter(fee -> feeDate(fee)!=null && !feeDate(fee).isBefore(yearStart)).toList()));
        response.setTotalFee(sum(fees));
        BigDecimal pendingAdvice = Objects.requireNonNullElse(feeDetailMapper.pendingAdviceFee(client.getCustomerId()), BigDecimal.ZERO);
        response.setPendingAdviceFee(pendingAdvice);
        response.setPendingFee(sum(fees.stream().filter(fee -> "PENDING".equals(normalize(resolveStatus(fee)))).toList())
                .add(pendingAdvice));
        response.setTypeAmounts(groupBy(fees, FeeDetail::getFeeType, ClientLabelSupport::feeTypeLabel));
        response.setProductAmounts(groupBy(fees, fee -> String.valueOf(fee.getProductId()), productId -> {
            if (!StringUtils.hasText(productId) || "null".equalsIgnoreCase(productId)) {
                return "现金账户";
            }
            PortfolioProduct product = productMapper.selectById(Long.valueOf(productId));
            return product == null ? "投顾组合" : product.getProductName();
        }));
        response.setTrends(buildTrends(fees));
        return response;
    }

    @Override
    public ClientFeeItemResponse detail(String authorization, Long feeId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        FeeDetail fee = feeDetailMapper.selectById(feeId);
        if (fee == null || !canViewFee(client.getCustomerId(), fee)) {
            throw new BusinessException(404, "费用不存在或无权查看");
        }
        return toItem(fee);
    }

    private List<FeeDetail> filteredFees(Long customerId, ClientFeeQueryRequest request) {
        List<WealthAccount> accounts = clientAccounts(customerId);
        if (accounts.isEmpty()) {
            return List.of();
        }
        List<Long> accountIds = accounts.stream().map(WealthAccount::getId).toList();
        Set<Long> visibleAccountIds = Set.copyOf(accountIds);
        return feeDetailMapper.selectList(new LambdaQueryWrapper<FeeDetail>()
                        .in(FeeDetail::getAccountId, accountIds)
                        .orderByDesc(FeeDetail::getChargeDate)
                        .orderByDesc(FeeDetail::getFeeDate)
                        .orderByDesc(FeeDetail::getId))
                .stream()
                .filter(fee -> visibleAccountIds.contains(fee.getAccountId()))
                .filter(fee -> request.getOrderId() == null || Objects.equals(request.getOrderId(),
                        fee.getOrderId() == null ? fee.getTradeOrderId() : fee.getOrderId()))
                .filter(fee -> !isDirty(fee.getFeeNo()) && !isDirty(fee.getRemark()) && !isDirty(fee.getFeeDescription()))
                .filter(fee -> !StringUtils.hasText(request.getFeeType()) || normalize(fee.getFeeType()).equals(normalize(request.getFeeType())))
                .filter(fee -> request.getProductId() == null || Objects.equals(fee.getProductId(), request.getProductId()))
                .filter(fee -> !StringUtils.hasText(request.getStatus()) || normalize(resolveStatus(fee)).equals(normalize(request.getStatus()))
                        || ("CHARGED".equals(normalize(request.getStatus())) && "DEBITED".equals(normalize(resolveStatus(fee)))))
                .filter(fee -> request.getStartDate() == null || feeDate(fee)!=null && !feeDate(fee).isBefore(request.getStartDate()))
                .filter(fee -> request.getEndDate() == null || feeDate(fee)!=null && !feeDate(fee).isAfter(request.getEndDate()))
                .toList();
    }

    private boolean canViewFee(Long customerId, FeeDetail fee) {
        if (fee.getAccountId() != null) {
            WealthAccount account = wealthAccountMapper.selectById(fee.getAccountId());
            return isVisibleClientAccount(customerId, account);
        }
        TradeOrder order = fee.getOrderId() == null ? null : tradeOrderMapper.selectById(fee.getOrderId());
        if (order == null && fee.getTradeOrderId() != null) {
            order = tradeOrderMapper.selectById(fee.getTradeOrderId());
        }
        WealthAccount account = order == null ? null : wealthAccountMapper.selectById(order.getWealthAccountId());
        return isVisibleClientAccount(customerId, account);
    }

    private List<WealthAccount> clientAccounts(Long customerId) {
        return wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, customerId)
                .eq(WealthAccount::getIsTestData, false)
                .orderByAsc(WealthAccount::getId));
    }

    private boolean isVisibleClientAccount(Long customerId, WealthAccount account) {
        return account != null
                && Objects.equals(account.getCustomerId(), customerId)
                && !Boolean.TRUE.equals(account.getIsTestData());
    }

    private ClientFeeItemResponse toItem(FeeDetail fee) {
        return toItem(fee, productMap(List.of(fee)), orderMap(List.of(fee)));
    }

    private ClientFeeItemResponse toItem(FeeDetail fee, Map<Long, PortfolioProduct> products, Map<Long, TradeOrder> orders) {
        ClientFeeItemResponse response = new ClientFeeItemResponse();
        PortfolioProduct product = fee.getProductId() == null ? null : products.get(fee.getProductId());
        Long orderId = fee.getOrderId() == null ? fee.getTradeOrderId() : fee.getOrderId();
        TradeOrder order = orderId == null ? null : orders.get(orderId);
        response.setFeeId(fee.getId());
        response.setFeeNo(StringUtils.hasText(fee.getFeeNo()) ? fee.getFeeNo() : "FEE" + fee.getId());
        response.setFeeType(fee.getFeeType());
        response.setFeeTypeLabel(ClientLabelSupport.feeTypeLabel(fee.getFeeType()));
        response.setProductId(fee.getProductId());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setOrderId(order == null ? fee.getOrderId() : order.getId());
        response.setOrderNo(order == null ? null : order.getOrderNo());
        response.setCalculationBase(safe(fee.getCalculationBase()));
        response.setFeeRate(fee.getFeeRate());
        response.setFeeAmount(safe(fee.getFeeAmount()));
        response.setStatus(resolveStatus(fee));
        response.setStatusLabel(ClientLabelSupport.feeStatusLabel(response.getStatus()));
        response.setChargeDate(feeDate(fee));
        response.setDescription(resolveDescription(fee));
        return response;
    }

    private Map<Long, PortfolioProduct> productMap(List<FeeDetail> fees) {
        List<Long> productIds = fees.stream()
                .map(FeeDetail::getProductId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(PortfolioProduct::getId, Function.identity(), (left, right) -> left));
    }

    private Map<Long, TradeOrder> orderMap(List<FeeDetail> fees) {
        List<Long> orderIds = fees.stream()
                .map(fee -> fee.getOrderId() == null ? fee.getTradeOrderId() : fee.getOrderId())
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        return tradeOrderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(TradeOrder::getId, Function.identity(), (left, right) -> left));
    }

    private List<ClientFeeSummaryResponse.AmountGroup> groupBy(List<FeeDetail> fees, Function<FeeDetail, String> keyMapper, Function<String, String> labelMapper) {
        Map<String, BigDecimal> grouped = fees.stream().filter(f -> feeDate(f)!=null)
                .collect(Collectors.groupingBy(keyMapper, LinkedHashMap::new,
                        Collectors.reducing(BigDecimal.ZERO, fee -> safe(fee.getFeeAmount()), BigDecimal::add)));
        return grouped.entrySet().stream().map(entry -> {
            ClientFeeSummaryResponse.AmountGroup item = new ClientFeeSummaryResponse.AmountGroup();
            item.setCode(entry.getKey());
            item.setName(labelMapper.apply(entry.getKey()));
            item.setAmount(entry.getValue());
            return item;
        }).toList();
    }

    private List<ClientFeeSummaryResponse.TrendPoint> buildTrends(List<FeeDetail> fees) {
        YearMonth start = YearMonth.from(LocalDate.now()).minusMonths(11);
        Map<YearMonth, BigDecimal> grouped = fees.stream().filter(f -> feeDate(f)!=null)
                .collect(Collectors.groupingBy(fee -> YearMonth.from(feeDate(fee)), LinkedHashMap::new,
                        Collectors.reducing(BigDecimal.ZERO, fee -> safe(fee.getFeeAmount()), BigDecimal::add)));
        return java.util.stream.IntStream.rangeClosed(0, 11).mapToObj(offset -> {
            YearMonth month = start.plusMonths(offset);
            ClientFeeSummaryResponse.TrendPoint point = new ClientFeeSummaryResponse.TrendPoint();
            point.setMonth(month.toString());
            point.setAmount(grouped.getOrDefault(month, BigDecimal.ZERO));
            return point;
        }).toList();
    }

    private BigDecimal sum(List<FeeDetail> fees) {
        return fees.stream().map(FeeDetail::getFeeAmount).map(this::safe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private LocalDate feeDate(FeeDetail fee) {
        if (fee.getChargeDate() != null) {
            return fee.getChargeDate();
        }
        return fee.getFeeDate();
    }

    private String resolveStatus(FeeDetail fee) {
        return StringUtils.hasText(fee.getStatus()) ? fee.getStatus() : "UNKNOWN";
    }

    private String resolveDescription(FeeDetail fee) {
        if (StringUtils.hasText(fee.getFeeDescription())) {
            return fee.getFeeDescription();
        }
        return StringUtils.hasText(fee.getRemark()) ? fee.getRemark() : ClientLabelSupport.feeTypeLabel(fee.getFeeType());
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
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
