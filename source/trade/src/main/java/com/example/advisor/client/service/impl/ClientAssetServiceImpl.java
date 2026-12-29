package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientAssetAllocationResponse;
import com.example.advisor.client.dto.ClientAssetSummaryResponse;
import com.example.advisor.client.dto.ClientAssetTrendPointResponse;
import com.example.advisor.client.dto.ClientFlowQueryRequest;
import com.example.advisor.client.dto.ClientHomeSummaryResponse;
import com.example.advisor.client.dto.ClientIncomeItemResponse;
import com.example.advisor.client.dto.ClientIncomeQueryRequest;
import com.example.advisor.client.dto.ClientProfileSummaryResponse;
import com.example.advisor.client.dto.ClientTransactionFlowItemResponse;
import com.example.advisor.client.entity.ClientMessage;
import com.example.advisor.client.mapper.ClientMessageMapper;
import com.example.advisor.client.service.ClientAssetService;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.entity.IncomeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.mapper.IncomeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.entity.AccountPosition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClientAssetServiceImpl implements ClientAssetService {

    private static final Set<String> PROCESSING_STATUS = Set.of("CREATED", "PENDING_APPROVAL", "SUBMITTED", "PROCESSING", "EXECUTING");

    private final ClientIdentityResolver clientIdentityResolver;
    private final WealthAccountMapper wealthAccountMapper;
    private final WealthAccountAssetMapper assetMapper;
    private final IncomeDetailMapper incomeDetailMapper;
    private final TransactionFlowMapper transactionFlowMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final PortfolioProductMapper productMapper;
    private final ClientMessageMapper messageMapper;
    private final CustomerMapper customerMapper;
    private final AccountPositionMapper positions;

    @Override
    public ClientHomeSummaryResponse homeSummary(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<WealthAccount> accounts = clientAccounts(client.getCustomerId());
        ClientHomeSummaryResponse response = new ClientHomeSummaryResponse();
        response.setCustomerName(client.getCustomerName());
        response.setMobileMasked(client.getMobile());
        response.setAssetSummary(buildSummary(client, accounts));
        response.setPositionCount(positionCount(accounts));
        response.setProcessingOrderCount(processingOrderCount(accounts));
        response.setUnreadMessageCount(unreadMessageCount(client.getCustomerId()));
        return response;
    }

    @Override
    public ClientAssetSummaryResponse currentAccount(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        WealthAccount account = primaryAccount(clientAccounts(client.getCustomerId()));
        return buildSummary(client, account == null ? List.of() : List.of(account));
    }

    @Override
    public ClientAssetSummaryResponse assetSummary(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        return buildSummary(client, clientAccounts(client.getCustomerId()));
    }

    @Override
    public ClientProfileSummaryResponse profileSummary(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<WealthAccount> accounts = clientAccounts(client.getCustomerId());
        Customer customer = customerMapper.selectById(client.getCustomerId());
        ClientProfileSummaryResponse response = new ClientProfileSummaryResponse();
        response.setCustomerId(client.getCustomerId());
        response.setCustomerName(client.getCustomerName());
        response.setCustomerNoMasked(ClientLabelSupport.maskAccountNo(client.getCustomerNo()));
        response.setMobileMasked(client.getMobile());
        String state=customerMapper.assessmentState(client.getCustomerId());
        response.setAssessmentStatus(state==null ? "UNASSESSED" : state);
        response.setOpeningCash(customerMapper.openingCash());
        response.setCustomerStatus(customer==null ? null : customer.getStatus());
        response.setRiskLevel(customer == null || !"VALID".equals(state) ? null : customer.getRiskLevel());
        response.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(response.getRiskLevel()));
        response.setAssetSummary(buildSummary(client, accounts));
        response.setPositionCount(positionCount(accounts));
        response.setOrderCount(orderCount(accounts));
        response.setProcessingOrderCount(processingOrderCount(accounts));
        response.setUnreadMessageCount(unreadMessageCount(client.getCustomerId()));
        return response;
    }

    @Override
    public PageResult<ClientIncomeItemResponse> incomeDetails(String authorization, ClientIncomeQueryRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<WealthAccount> accounts = clientAccounts(client.getCustomerId());
        if (accounts.isEmpty()) {
            return page(List.of(), request.resolvedPage(), request.resolvedSize());
        }
        List<Long> accountIds = accounts.stream().map(WealthAccount::getId).toList();
        Map<Long, BigDecimal> accountAssets = latestAssetMap(accountIds).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> safe(entry.getValue().getTotalAsset())));
        Page<IncomeDetail> result = incomeDetailMapper.selectPage(new Page<>(request.resolvedPage(), request.resolvedSize()),
                new LambdaQueryWrapper<IncomeDetail>()
                        .eq(request.getFundId() != null, IncomeDetail::getFundId, request.getFundId())
                        .in(IncomeDetail::getAccountId, accountIds)
                        .eq(StringUtils.hasText(request.getIncomeType()), IncomeDetail::getIncomeType, ClientLabelSupport.normalize(request.getIncomeType()))
                        .eq(request.getProductId() != null, IncomeDetail::getProductId, request.getProductId())
                        .ge(request.getStartDate() != null, IncomeDetail::getIncomeDate, request.getStartDate())
                        .le(request.getEndDate() != null, IncomeDetail::getIncomeDate, request.getEndDate())
                        .orderByDesc(IncomeDetail::getIncomeDate)
                        .orderByDesc(IncomeDetail::getId));
        List<Long> ids = result.getRecords().stream().map(IncomeDetail::getProductId).distinct().toList();
        Map<Long,PortfolioProduct> products = ids.isEmpty() ? Map.of() : productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(PortfolioProduct::getId,Function.identity()));
        var records = result.getRecords().stream()
                .map(item -> toIncomeItem(item, accountAssets.getOrDefault(item.getAccountId(), BigDecimal.ZERO), products))
                .toList();
        return PageResult.<ClientIncomeItemResponse>builder().records(records).total(result.getTotal())
                .pageNo(result.getCurrent()).pageSize(result.getSize()).build();
    }

    @Override
    public PageResult<ClientTransactionFlowItemResponse> transactionFlows(String authorization, ClientFlowQueryRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<WealthAccount> accounts = clientAccounts(client.getCustomerId());
        if (accounts.isEmpty()) {
            return page(List.of(), request.resolvedPage(), request.resolvedSize());
        }
        List<Long> accountIds = accounts.stream().map(WealthAccount::getId).toList();
        LambdaQueryWrapper<TransactionFlow> wrapper = new LambdaQueryWrapper<TransactionFlow>()
                .eq(TransactionFlow::getCustomerId, client.getCustomerId())
                .in(TransactionFlow::getAccountId, accountIds)
                .eq(request.getOrderId() != null, TransactionFlow::getTradeOrderId, request.getOrderId())
                .eq(StringUtils.hasText(request.getFlowType()), TransactionFlow::getFlowType, ClientLabelSupport.normalize(request.getFlowType()))
                .eq(request.getProductId() != null, TransactionFlow::getProductId, request.getProductId())
                .ge(request.getStartDate() != null, TransactionFlow::getFlowTime, request.getStartDate() == null ? null : request.getStartDate().atStartOfDay())
                .lt(request.getEndDate() != null, TransactionFlow::getFlowTime, request.getEndDate() == null ? null : request.getEndDate().plusDays(1).atStartOfDay())
                .orderByDesc(TransactionFlow::getFlowTime)
                .orderByDesc(TransactionFlow::getId);
        Page<TransactionFlow> flowPage = transactionFlowMapper.selectPage(new Page<>(request.resolvedPage(), request.resolvedSize()), wrapper);
        List<TransactionFlow> flows = flowPage.getRecords();
        Map<Long, TradeOrder> orders = tradeOrderMap(flows);
        Map<Long, PortfolioProduct> products = productMap(flows);
        List<ClientTransactionFlowItemResponse> records = flows.stream()
                .map(flow -> toFlowItem(flow, orders, products))
                .toList();
        return PageResult.<ClientTransactionFlowItemResponse>builder()
                .records(records)
                .total(flowPage.getTotal())
                .pageNo(flowPage.getCurrent())
                .pageSize(flowPage.getSize())
                .build();
    }

    private final com.example.advisor.trade.service.impl.TradeFunding funding;

    private ClientAssetSummaryResponse buildSummary(AuthenticatedClient client, List<WealthAccount> accounts) {
        ClientAssetSummaryResponse response = new ClientAssetSummaryResponse();
        response.setCustomerName(client.getCustomerName());
        WealthAccount primary = primaryAccount(accounts);
        if (primary != null) {
            response.setAccountId(primary.getId());
            response.setAccountNoMasked(ClientLabelSupport.maskAccountNo(primary.getAccountNo()));
            response.setStatus(primary.getStatus());
            response.setStatusLabel(ClientLabelSupport.orderStatusLabel(primary.getStatus()));
        }
        if (accounts.isEmpty()) {
            response.setAllocations(buildAllocations(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
            return response;
        }
        List<Long> accountIds = accounts.stream().map(WealthAccount::getId).toList();
        var rows = assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                .in(WealthAccountAsset::getAccountId,accountIds)
                .orderByDesc(WealthAccountAsset::getAssetDate));
        var byDate = rows.stream().collect(Collectors.groupingBy(WealthAccountAsset::getAssetDate,
                () -> new java.util.TreeMap<LocalDate,List<WealthAccountAsset>>(Comparator.reverseOrder()),
                Collectors.toList()));
        var common = byDate.entrySet().stream().filter(e -> e.getValue().size()==accounts.size()).findFirst();
        response.setAccountCount(accounts.size());
        var latestAssets = common.map(entry -> entry.getValue().stream()
                    .collect(Collectors.toMap(WealthAccountAsset::getAccountId,Function.identity())))
                .orElse(Map.of());
        response.setCoveredAccounts(latestAssets.size());
        if(common.isEmpty()){
            response.setValuationNotice("暂无全账户共同估值日，展示当前账户账面余额，不合并异日收益。");
        }else if(!common.get().getKey().equals(byDate.firstKey())){
            response.setValuationNotice("按最近共同估值日汇总。最新日期 " + byDate.firstKey() + " 仅有 "
                    +byDate.firstEntry().getValue().size()+" / "+accounts.size()+" 个账户快照。");
        }
        var newestIds=byDate.isEmpty()?Set.<Long>of():byDate.firstEntry().getValue().stream()
                .map(WealthAccountAsset::getAccountId).collect(Collectors.toSet());
        if (response.getValuationNotice()!=null) {
            var missing=accounts.stream().filter(w->!newestIds.contains(w.getId()))
                    .map(w->ClientLabelSupport.maskAccountNo(w.getAccountNo())).collect(Collectors.joining("、"));
            if(!missing.isEmpty()) response.setValuationNotice(response.getValuationNotice()+" 缺少快照的账户 "+missing+"。");
        }
        Map<Long,BigDecimal> current=common.isPresent()?Map.of():positions.selectList(
               new LambdaQueryWrapper<AccountPosition>().in(AccountPosition::getWealthAccountId,accountIds)
               .gt(AccountPosition::getShareAmount,BigDecimal.ZERO)).stream().collect(Collectors.toMap(
                   AccountPosition::getWealthAccountId,x->safe(x.getMarketValue()),BigDecimal::add));
        BigDecimal totalAsset = BigDecimal.ZERO;
        BigDecimal availableCash = BigDecimal.ZERO;
        BigDecimal yesterdayIncome = BigDecimal.ZERO;
        BigDecimal accumulatedIncome = BigDecimal.ZERO;
        BigDecimal portfolioAsset = BigDecimal.ZERO;
        LocalDate assetDate = null;
        LocalDateTime updatedAt = null;
        for (WealthAccount account : accounts) {
            WealthAccountAsset asset = latestAssets.get(account.getId());
            var total=asset==null?safe(account.getTotalAsset()):safe(asset.getTotalAsset());
            var cash=asset==null?safe(account.getAvailableCash()):safe(asset.getAvailableAmount());
            var market=asset==null?current.getOrDefault(account.getId(),BigDecimal.ZERO):safe(asset.getMarketValue());
            response.getBalances().add(new ClientAssetSummaryResponse.AccountBalance(account.getId(),
                ClientLabelSupport.maskAccountNo(account.getAccountNo()),asset==null?null:asset.getAssetDate(),total,cash,market));
            totalAsset = totalAsset.add(total);
            availableCash = availableCash.add(cash);
            yesterdayIncome = yesterdayIncome.add(asset == null ? BigDecimal.ZERO : safe(asset.getDailyIncome()));
            accumulatedIncome = accumulatedIncome.add(asset == null ? BigDecimal.ZERO : safe(asset.getAccumulatedIncome()));
            portfolioAsset = portfolioAsset.add(market);
            if (asset != null && (assetDate == null || asset.getAssetDate().isAfter(assetDate))) {
                assetDate = asset.getAssetDate();
            }
            LocalDateTime accountUpdated = asset == null ? account.getUpdatedAt() : asset.getUpdatedAt();
            if (accountUpdated != null && (updatedAt == null || accountUpdated.isAfter(updatedAt))) {
                updatedAt = accountUpdated;
            }
        }
        BigDecimal cashAsset = availableCash;
        BigDecimal fundAsset = BigDecimal.ZERO;
        BigDecimal otherAsset = totalAsset.subtract(portfolioAsset).subtract(cashAsset);
        if (otherAsset.compareTo(BigDecimal.ZERO) < 0) {
            otherAsset = BigDecimal.ZERO;
        }
        response.setTotalAsset(totalAsset);
        response.setAvailableCash(availableCash);
        response.setYesterdayIncome(yesterdayIncome);
        response.setAccumulatedIncome(accumulatedIncome);
        response.setFundAsset(fundAsset);
        response.setPortfolioAsset(portfolioAsset);
        response.setCashAsset(cashAsset);
        var pending = funding.pendingForCustomer(client.getCustomerId());
        response.setPendingProceeds(pending);
        response.setInTransit(pending.stream().map(line -> line.remaining()).reduce(BigDecimal.ZERO, BigDecimal::add));
        response.setOtherAsset(otherAsset);
        response.setAssetDate(assetDate);
        response.setUpdatedAt(updatedAt);
        response.setAllocations(buildAllocations(fundAsset, portfolioAsset, cashAsset, otherAsset, totalAsset));
        response.setTrends(buildTrend(accounts,byDate));
        return response;
    }

    private List<WealthAccount> clientAccounts(Long customerId) {
        return wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, customerId)
                .eq(WealthAccount::getIsTestData, false)
                .in(WealthAccount::getStatus, "ACTIVE", "OPEN")
                .orderByDesc(WealthAccount::getTotalAsset)
                .orderByAsc(WealthAccount::getId));
    }

    private WealthAccount primaryAccount(List<WealthAccount> accounts) {
        return accounts.stream()
                .max(Comparator.comparing((WealthAccount account) -> safe(account.getTotalAsset()))
                        .thenComparing(WealthAccount::getId))
                .orElse(null);
    }

    private Map<Long, WealthAccountAsset> latestAssetMap(List<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        return assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                        .in(WealthAccountAsset::getAccountId, accountIds)
                        .orderByDesc(WealthAccountAsset::getAssetDate)
                        .orderByDesc(WealthAccountAsset::getId))
                .stream()
                .collect(Collectors.toMap(WealthAccountAsset::getAccountId, Function.identity(), (left, right) -> left));
    }

    private List<ClientAssetAllocationResponse> buildAllocations(BigDecimal fundAsset, BigDecimal portfolioAsset,
                                                                 BigDecimal cashAsset, BigDecimal otherAsset,
                                                                 BigDecimal totalAsset) {
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        values.put("FUND", fundAsset);
        values.put("PORTFOLIO", portfolioAsset);
        values.put("CASH", cashAsset);
        values.put("OTHER", otherAsset);
        return values.entrySet().stream().map(entry -> {
            ClientAssetAllocationResponse item = new ClientAssetAllocationResponse();
            item.setAssetType(entry.getKey());
            item.setAssetTypeLabel(ClientLabelSupport.assetTypeLabel(entry.getKey()));
            item.setAmount(safe(entry.getValue()));
            item.setRatio(percent(item.getAmount(), totalAsset));
            return item;
        }).toList();
    }

    private List<ClientAssetTrendPointResponse> buildTrend(List<WealthAccount> accounts,
            Map<LocalDate,List<WealthAccountAsset>> grouped) {
        var out = new java.util.ArrayList<ClientAssetTrendPointResponse>();
        for (var date : new java.util.TreeSet<>(grouped.keySet())) {
            var day = grouped.get(date);
            if (day.size()!=accounts.size()) continue;
            var point = new ClientAssetTrendPointResponse();
            point.setDate(date);
            point.setTotalAsset(sum(day, WealthAccountAsset::getTotalAsset));
            point.setAccumulatedIncome(sum(day, WealthAccountAsset::getAccumulatedIncome));
            point.setDailyIncome(sum(day, WealthAccountAsset::getDailyIncome));
            out.add(point);
        }
        return out.subList(Math.max(0, out.size()-30),out.size());
    }

    private long positionCount(List<WealthAccount> accounts) {
        if (accounts.isEmpty()) return 0;
        return positions.selectList(new LambdaQueryWrapper<AccountPosition>()
                .in(AccountPosition::getWealthAccountId,accounts.stream().map(WealthAccount::getId).toList())
                .gt(AccountPosition::getShareAmount,BigDecimal.ZERO)).stream()
                .map(AccountPosition::getFundId).distinct().count();
    }

    private long orderCount(List<WealthAccount> accounts) {
        if (accounts.isEmpty()) {
            return 0;
        }
        return tradeOrderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .in(TradeOrder::getWealthAccountId, accounts.stream().map(WealthAccount::getId).toList()));
    }

    private long processingOrderCount(List<WealthAccount> accounts) {
        if (accounts.isEmpty()) {
            return 0;
        }
        return tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                        .in(TradeOrder::getWealthAccountId, accounts.stream().map(WealthAccount::getId).toList()))
                .stream()
                .filter(order -> PROCESSING_STATUS.contains(ClientLabelSupport.normalize(order.getStatus())))
                .count();
    }

    private long unreadMessageCount(Long customerId) {
        return messageMapper.selectCount(new LambdaQueryWrapper<ClientMessage>()
                .eq(ClientMessage::getCustomerId, customerId)
                .ne(ClientMessage::getReadStatus, "READ"));
    }

    private ClientIncomeItemResponse toIncomeItem(IncomeDetail item, BigDecimal accountAsset, Map<Long,PortfolioProduct> products) {
        ClientIncomeItemResponse response = new ClientIncomeItemResponse();
        response.setIncomeId(item.getId());
        response.setProductId(item.getProductId());
        response.setFundId(item.getFundId());
        response.setProductName(productName(item.getProductId(),products));
        response.setIncomeDate(item.getIncomeDate());
        response.setIncomeType(item.getIncomeType());
        response.setIncomeTypeLabel(ClientLabelSupport.incomeTypeLabel(item.getIncomeType()));
        response.setIncomeAmount(safe(item.getIncomeAmount()));
        response.setAccumulatedIncome(safe(item.getAccumulatedIncome()));
        response.setIncomeRate(percent(response.getIncomeAmount(), accountAsset));
        return response;
    }

    private ClientTransactionFlowItemResponse toFlowItem(
            TransactionFlow flow,
            Map<Long, TradeOrder> orders,
            Map<Long, PortfolioProduct> products
    ) {
        TradeOrder order = flow.getTradeOrderId() == null ? null : orders.get(flow.getTradeOrderId());
        ClientTransactionFlowItemResponse response = new ClientTransactionFlowItemResponse();
        response.setFlowId(flow.getId());
        response.setFlowNo(StringUtils.hasText(flow.getFlowNo()) ? flow.getFlowNo() : "FLOW" + flow.getId());
        response.setFlowType(flow.getFlowType());
        response.setFlowTypeLabel(ClientLabelSupport.transactionFlowTypeLabel(flow.getFlowType()));
        response.setProductId(flow.getProductId());
        response.setProductName(productName(flow.getProductId(), products));
        response.setOrderId(order == null ? flow.getTradeOrderId() : order.getId());
        response.setOrderNo(order == null ? null : order.getOrderNo());
        response.setAmount(safe(flow.getAmount()));
        response.setBeforeAmount(safe(flow.getBeforeAmount()));
        response.setAfterAmount(safe(flow.getAfterAmount()));
        response.setStatus(flow.getStatus());
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(flow.getStatus()));
        response.setFlowTime(flow.getFlowTime());
        response.setSummary(StringUtils.hasText(flow.getRemark()) ? flow.getRemark() : response.getFlowTypeLabel());
        return response;
    }

    private String productName(Long productId) {
        return productName(productId, Map.of());
    }

    private String productName(Long productId, Map<Long, PortfolioProduct> products) {
        if (productId == null) {
            return "现金账户";
        }
        PortfolioProduct product = products.get(productId);
        if (product == null && products.isEmpty()) {
            product = productMapper.selectById(productId);
        }
        return product == null ? "投顾组合" : product.getProductName();
    }

    private Map<Long, TradeOrder> tradeOrderMap(List<TransactionFlow> flows) {
        List<Long> orderIds = flows.stream()
                .map(TransactionFlow::getTradeOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        return tradeOrderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(TradeOrder::getId, Function.identity(), (left, right) -> left));
    }

    private Map<Long, PortfolioProduct> productMap(List<TransactionFlow> flows) {
        List<Long> productIds = flows.stream()
                .map(TransactionFlow::getProductId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(PortfolioProduct::getId, Function.identity(), (left, right) -> left));
    }

    private BigDecimal sum(List<WealthAccountAsset> items, Function<WealthAccountAsset, BigDecimal> mapper) {
        return items.stream().map(mapper).map(this::safe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return safe(numerator).multiply(BigDecimal.valueOf(100)).divide(denominator, 6, RoundingMode.HALF_UP);
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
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
