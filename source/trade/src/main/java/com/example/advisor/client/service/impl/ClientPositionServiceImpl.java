package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientFeeItemResponse;
import com.example.advisor.client.dto.ClientPositionDetailResponse;
import com.example.advisor.client.dto.ClientPositionListResponse;
import com.example.advisor.client.entity.ClientInvestmentReport;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.client.service.ClientPositionService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.PortfolioProductDisclosure;
import com.example.advisor.portfolio.entity.ProductPerformance;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.client.service.ClientDisclosureService;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.ProductPerformanceMapper;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.client.mapper.ClientInvestmentReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClientPositionServiceImpl implements ClientPositionService {


    private final ClientIdentityResolver clientIdentityResolver;
    private final WealthAccountMapper wealthAccountMapper;
    private final WealthAccountAssetMapper assetMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final PortfolioProductMapper productMapper;
    private final PortfolioHoldingMapper holdingMapper;
    private final ProductPerformanceMapper performanceMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final ClientDisclosureService disclosureService;
    private final ClientInvestmentReportMapper reportMapper;
    private final CustomerMapper customerMapper;

    @Override
    public PageResult<ClientPositionListResponse> list(String authorization, Integer pageNo, Integer pageSize, String positionType) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<ClientPositionListResponse> records = clientAccounts(client.getCustomerId()).stream()
                .filter(account -> productMapper.selectById(account.getProductId()) != null)
                .map(this::toListItem)
                .filter(item -> !StringUtils.hasText(positionType) || ClientLabelSupport.normalize(item.getPositionType()).equals(ClientLabelSupport.normalize(positionType)))
                .toList();
        long page = pageNo == null || pageNo < 1 ? 1 : pageNo;
        long size = pageSize == null || pageSize < 1 ? 10 : Math.min(200, pageSize);
        return page(records, page, size);
    }

    @Override
    public ClientPositionDetailResponse detail(String authorization, Long positionId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        WealthAccount account = wealthAccountMapper.selectById(positionId);
        if (account == null
                || !Objects.equals(account.getCustomerId(), client.getCustomerId())
                || Boolean.TRUE.equals(account.getIsTestData())) {
            throw new BusinessException(404, "持仓不存在或无权查看");
        }
        PortfolioProduct product = productMapper.selectById(account.getProductId());
        if (product == null) {
            throw new BusinessException(404, "持仓产品不存在");
        }
        List<AccountPosition> positions = accountPositionMapper.selectList(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId, account.getId())
                .orderByDesc(AccountPosition::getMarketValue)
                .orderByAsc(AccountPosition::getId));
        LocalDate curveStartDate = resolveCurveStartDate(account.getId());
        List<WealthAccountAsset> assets = assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, account.getId())
                .ge(WealthAccountAsset::getAssetDate, curveStartDate)
                .orderByAsc(WealthAccountAsset::getAssetDate)
                .orderByAsc(WealthAccountAsset::getId));
        List<ProductPerformance> performances = performanceMapper.selectList(new LambdaQueryWrapper<ProductPerformance>()
                .eq(ProductPerformance::getProductId, product.getId())
                .ge(ProductPerformance::getPerformanceDate, curveStartDate)
                .orderByAsc(ProductPerformance::getPerformanceDate));

        ClientPositionDetailResponse response = new ClientPositionDetailResponse();
        fillOverview(response.getOverview(), account, product, positions, latestAsset(assets));
        response.setIncomeTrend(buildCurve(account, assets, performances));
        response.setComponentFunds(buildComponents(product.getId(), positions, response.getOverview().getMarketValue()));
        response.setAssetAllocation(buildAllocation(response.getComponentFunds(), response.getOverview().getMarketValue()));
        response.setHistoryTrades(buildHistoryTrades(account));
        response.setFees(positionFees(account).stream().map(this::toFeeItem).toList());
        response.setDisclosureReport(buildDisclosureReport(client, product, account));
        response.setRisk(buildRisk(client, product, response.getComponentFunds(), performances));
        return response;
    }

    private LocalDate resolveCurveStartDate(Long accountId) {
        WealthAccountAsset latestAsset = latestAsset(assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, accountId)
                .orderByDesc(WealthAccountAsset::getAssetDate)
                .last("LIMIT 1")));
        LocalDate anchorDate = latestAsset == null ? LocalDate.now() : latestAsset.getAssetDate();
        return anchorDate.minusDays(179);
    }

    private List<WealthAccount> clientAccounts(Long customerId) {
        return wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, customerId)
                .eq(WealthAccount::getIsTestData, false)
                .in(WealthAccount::getStatus, "ACTIVE", "OPEN")
                .orderByDesc(WealthAccount::getTotalAsset)
                .orderByAsc(WealthAccount::getId));
    }

    private ClientPositionListResponse toListItem(WealthAccount account) {
        PortfolioProduct product = productMapper.selectById(account.getProductId());
        WealthAccountAsset asset = latestAsset(assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, account.getId())
                .orderByDesc(WealthAccountAsset::getAssetDate)
                .last("LIMIT 1")));
        List<AccountPosition> positions = accountPositionMapper.selectList(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId, account.getId()));
        BigDecimal marketValue = sumPositions(positions, AccountPosition::getMarketValue);
        BigDecimal costAmount = sumPositions(positions, AccountPosition::getCostAmount);
        BigDecimal accumulatedIncome = asset == null ? marketValue.subtract(costAmount) : safe(asset.getAccumulatedIncome());
        BigDecimal nav = product == null ? BigDecimal.ONE : latestNav(product.getId());
        BigDecimal holdingShare = nav.compareTo(BigDecimal.ZERO) > 0 ? marketValue.divide(nav, 6, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal redeemingShare = safe(tradeOrderMapper.pendingRedemptionShares(account.getId(), nav)).setScale(6, RoundingMode.HALF_UP).min(holdingShare);
        BigDecimal availableShare = holdingShare.subtract(redeemingShare).max(BigDecimal.ZERO);
        boolean redemptionPending = redeemingShare.compareTo(BigDecimal.ZERO) > 0;
        ClientPositionListResponse response = new ClientPositionListResponse();
        response.setPositionId(account.getId());
        response.setAccountId(account.getId());
        response.setProductId(account.getProductId());
        response.setPositionType("PORTFOLIO");
        response.setPositionTypeLabel("组合");
        response.setProductCode(product == null ? null : product.getProductCode());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setRiskLevel(product == null ? null : product.getRiskLevel());
        response.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(response.getRiskLevel()));
        response.setHoldingAmount(marketValue);
        response.setHoldingShare(holdingShare);
        response.setMarketValue(marketValue);
        response.setCostAmount(costAmount);
        response.setAvailableShare(availableShare);
        response.setFrozenShare(redeemingShare);
        response.setRedeemingShare(redeemingShare);
        response.setTodayIncome(asset == null ? BigDecimal.ZERO : safe(asset.getDailyIncome()));
        response.setAccumulatedIncome(accumulatedIncome);
        response.setReturnRate(percent(accumulatedIncome, costAmount));
        response.setStatus(account.getStatus());
        response.setStatusLabel(redemptionPending ? "赎回处理中" : ClientLabelSupport.orderStatusLabel(account.getStatus()));
        response.setRedemptionPending(redemptionPending);
        response.setStatusNote(redemptionPending ? "赎回在途份额已冻结，待确认后扣减持有份额并更新到账金额。" : null);
        response.setStartTime(account.getCreatedAt());
        return response;
    }

    private void fillOverview(ClientPositionDetailResponse.PositionOverview target, WealthAccount account, PortfolioProduct product,
                              List<AccountPosition> positions, WealthAccountAsset asset) {
        BigDecimal marketValue = sumPositions(positions, AccountPosition::getMarketValue);
        BigDecimal costAmount = sumPositions(positions, AccountPosition::getCostAmount);
        BigDecimal accumulatedIncome = asset == null ? marketValue.subtract(costAmount) : safe(asset.getAccumulatedIncome());
        BigDecimal nav = latestNav(product.getId());
        BigDecimal holdingShare = nav.compareTo(BigDecimal.ZERO) > 0 ? marketValue.divide(nav, 6, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal redeemingShare = safe(tradeOrderMapper.pendingRedemptionShares(account.getId(), nav)).setScale(6, RoundingMode.HALF_UP).min(holdingShare);
        BigDecimal availableShare = holdingShare.subtract(redeemingShare).max(BigDecimal.ZERO);
        boolean redemptionPending = redeemingShare.compareTo(BigDecimal.ZERO) > 0;
        target.setPositionId(account.getId());
        target.setAccountId(account.getId());
        target.setProductId(product.getId());
        target.setPositionType("PORTFOLIO");
        target.setPositionTypeLabel("组合");
        target.setProductCode(product.getProductCode());
        target.setProductName(product.getProductName());
        target.setRiskLevel(product.getRiskLevel());
        target.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(product.getRiskLevel()));
        target.setAvailableCash(account.getAvailableCash());
        target.setFrozenAmount(account.getFrozenAmount());
        target.setHoldingAmount(marketValue);
        target.setHoldingShare(holdingShare);
        target.setCostAmount(costAmount);
        target.setMarketValue(marketValue);
        target.setAvailableShare(availableShare);
        target.setFrozenShare(redeemingShare);
        target.setRedeemingShare(redeemingShare);
        target.setTodayIncome(asset == null ? BigDecimal.ZERO : safe(asset.getDailyIncome()));
        target.setAccumulatedIncome(accumulatedIncome);
        target.setReturnRate(percent(accumulatedIncome, costAmount));
        target.setStatus(account.getStatus());
        target.setStatusLabel(redemptionPending ? "赎回处理中" : ClientLabelSupport.orderStatusLabel(account.getStatus()));
        target.setRedemptionPending(redemptionPending);
        target.setStatusNote(redemptionPending ? "赎回在途份额已冻结，待确认后扣减持有份额并更新到账金额。" : null);
        target.setStartTime(account.getCreatedAt());
    }

    private List<ClientPositionDetailResponse.CurvePoint> buildCurve(WealthAccount account, List<WealthAccountAsset> assets, List<ProductPerformance> performances) {
        Map<LocalDate, ProductPerformance> performanceMap = performances.stream()
                .collect(Collectors.toMap(ProductPerformance::getPerformanceDate, Function.identity(), (left, right) -> right));
        if (assets.isEmpty()) {
            WealthAccountAsset snapshot = latestAsset(assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                    .eq(WealthAccountAsset::getAccountId, account.getId())
                    .orderByDesc(WealthAccountAsset::getAssetDate)
                    .last("LIMIT 1")));
            if (snapshot == null) {
                return List.of();
            }
            assets = List.of(snapshot);
        }
        BigDecimal firstAsset = safe(assets.get(0).getMarketValue());
        return assets.stream().map(asset -> {
            ClientPositionDetailResponse.CurvePoint point = new ClientPositionDetailResponse.CurvePoint();
            ProductPerformance performance = performanceMap.get(asset.getAssetDate());
            point.setDate(asset.getAssetDate());
            point.setMarketValue(safe(asset.getMarketValue()));
            point.setDailyIncome(safe(asset.getDailyIncome()));
            point.setAccumulatedIncome(safe(asset.getAccumulatedIncome()));
            point.setReturnRate(percent(point.getMarketValue().subtract(firstAsset), firstAsset));
            point.setProductNav(performance == null ? BigDecimal.ZERO : safe(performance.getNav()));
            return point;
        }).toList();
    }

    private List<ClientPositionDetailResponse.ComponentFund> buildComponents(Long productId, List<AccountPosition> positions, BigDecimal totalMarketValue) {
        Map<Long, AccountPosition> positionMap = positions.stream()
                .collect(Collectors.toMap(AccountPosition::getFundId, Function.identity(), (left, right) -> left));
        return holdingMapper.selectHoldingList(productId).stream().map(holding -> {
            AccountPosition position = positionMap.get(holding.getFundId());
            BigDecimal marketValue = position == null
                    ? BigDecimal.ZERO
                    : safe(position.getMarketValue());
            ClientPositionDetailResponse.ComponentFund item = new ClientPositionDetailResponse.ComponentFund();
            item.setFundId(holding.getFundId());
            item.setFundCode(holding.getFundCode());
            item.setFundName(holding.getFundName());
            item.setFundType(holding.getFundType());
            item.setFundTypeLabel(ClientLabelSupport.fundTypeLabel(holding.getFundType()));
            item.setTargetWeight(percentWeight(holding.getTargetWeight()));
            item.setCurrentWeight(percent(marketValue, totalMarketValue));
            item.setMarketValue(marketValue);
            item.setIncomeContribution(position == null ? BigDecimal.ZERO : safe(position.getMarketValue()).subtract(safe(position.getCostAmount())));
            return item;
        }).toList();
    }

    private List<ClientPositionDetailResponse.AssetAllocation> buildAllocation(List<ClientPositionDetailResponse.ComponentFund> components, BigDecimal totalMarketValue) {
        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        for (ClientPositionDetailResponse.ComponentFund component : components) {
            String assetType = assetType(component.getFundType());
            amounts.merge(assetType, safe(component.getMarketValue()), BigDecimal::add);
        }
        return amounts.entrySet().stream().map(entry -> {
            ClientPositionDetailResponse.AssetAllocation allocation = new ClientPositionDetailResponse.AssetAllocation();
            allocation.setAssetType(entry.getKey());
            allocation.setAssetTypeLabel(ClientLabelSupport.assetTypeLabel(entry.getKey()));
            allocation.setAmount(entry.getValue());
            allocation.setRatio(percent(entry.getValue(), totalMarketValue));
            return allocation;
        }).toList();
    }

    private List<ClientPositionDetailResponse.HistoryTrade> buildHistoryTrades(WealthAccount account) {
        return tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                        .eq(TradeOrder::getWealthAccountId, account.getId())
                        .eq(TradeOrder::getProductId, account.getProductId())
                        .orderByDesc(TradeOrder::getSubmittedAt)
                        .orderByDesc(TradeOrder::getCreatedAt)
                        .last("LIMIT 20"))
                .stream().map(order -> {
                    ClientPositionDetailResponse.HistoryTrade trade = new ClientPositionDetailResponse.HistoryTrade();
                    BigDecimal amount = sumOrderAmount(order.getId());
                    BigDecimal confirmed = sumConfirmedAmount(order.getId());
                    trade.setOrderId(order.getId());
                    trade.setOrderNo(order.getOrderNo());
                    trade.setTradeType(order.getOrderType());
                    trade.setTradeTypeLabel(ClientLabelSupport.tradeTypeLabel(order.getOrderType()));
                    trade.setAmount(amount);
                    trade.setConfirmedAmount(confirmed);
                    trade.setStatus(order.getStatus());
                    trade.setStatusLabel(ClientLabelSupport.orderStatusLabel(order.getStatus()));
                    trade.setTradeTime(order.getSubmittedAt() == null ? order.getCreatedAt() : order.getSubmittedAt());
                    return trade;
                }).toList();
    }

    private ClientPositionDetailResponse.DisclosureReport buildDisclosureReport(AuthenticatedClient client, PortfolioProduct product, WealthAccount account) {
        ClientPositionDetailResponse.DisclosureReport result = new ClientPositionDetailResponse.DisclosureReport();
        List<PortfolioProductDisclosure> disclosures = disclosureService.visibleForProduct(client,product.getId());
        disclosures.stream().findFirst().ifPresent(disclosure -> result.setLatestDisclosure(toDisclosure(disclosure)));
        result.setRiskNotices(disclosures.stream()
                .filter(disclosure -> "RISK_NOTICE".equals(ClientLabelSupport.normalize(disclosure.getDisclosureType())))
                .limit(3)
                .map(PortfolioProductDisclosure::getTitle)
                .toList());
        result.setLatestMonthlyReport(latestReport(client.getCustomerId(), account.getId(), "MONTHLY"));
        result.setLatestQuarterlyReport(latestReport(client.getCustomerId(), account.getId(), "QUARTERLY"));
        return result;
    }

    private ClientPositionDetailResponse.RiskInfo buildRisk(AuthenticatedClient client, PortfolioProduct product,
                                                            List<ClientPositionDetailResponse.ComponentFund> components,
                                                            List<ProductPerformance> performances) {
        Customer customer = customerMapper.selectById(client.getCustomerId());
        ClientPositionDetailResponse.RiskInfo risk = new ClientPositionDetailResponse.RiskInfo();
        risk.setProductRiskLevel(product.getRiskLevel());
        risk.setProductRiskLevelLabel(ClientLabelSupport.riskLevelLabel(product.getRiskLevel()));
        risk.setCustomerRiskLevel(customer == null ? null : customer.getRiskLevel());
        risk.setCustomerRiskLevelLabel(ClientLabelSupport.riskLevelLabel(risk.getCustomerRiskLevel()));
        risk.setMaxDrawdown(maxDrawdown(performances));
        risk.setVolatility(volatility(performances));
        risk.setConcentration(components.stream()
                .map(ClientPositionDetailResponse.ComponentFund::getCurrentWeight)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO));
        risk.getRiskTips().add("组合净值可能随市场波动发生变化，请结合自身风险承受能力持续关注。");
        if (risk.getConcentration().compareTo(BigDecimal.valueOf(40)) > 0) {
            risk.getRiskTips().add("单一成分占比较高，建议关注集中度风险。");
        }
        if (risk.getMaxDrawdown().compareTo(BigDecimal.valueOf(5)) > 0) {
            risk.getRiskTips().add("近期最大回撤高于稳健阈值，请关注调仓通知和风险提示。");
        }
        return risk;
    }

    private ClientPositionDetailResponse.DisclosureLink toDisclosure(PortfolioProductDisclosure disclosure) {
        ClientPositionDetailResponse.DisclosureLink link = new ClientPositionDetailResponse.DisclosureLink();
        link.setId(disclosure.getId());
        link.setTitle(disclosure.getTitle());
        link.setTypeLabel(ClientLabelSupport.disclosureTypeLabel(disclosure.getDisclosureType()));
        link.setPublishTime(disclosure.getPublishTime());
        link.setPath("/client/disclosures/" + disclosure.getId());
        return link;
    }

    private ClientPositionDetailResponse.ReportLink latestReport(Long customerId, Long accountId, String type) {
        ClientInvestmentReport report = reportMapper.selectOne(new LambdaQueryWrapper<ClientInvestmentReport>()
                .eq(ClientInvestmentReport::getCustomerId, customerId)
                .eq(ClientInvestmentReport::getAccountId, accountId)
                .eq(ClientInvestmentReport::getReportType, type)
                .eq(ClientInvestmentReport::getStatus, "PUBLISHED")
                .orderByDesc(ClientInvestmentReport::getPeriodEnd)
                .orderByDesc(ClientInvestmentReport::getId)
                .last("LIMIT 1"));
        if (report == null) {
            return null;
        }
        ClientPositionDetailResponse.ReportLink link = new ClientPositionDetailResponse.ReportLink();
        link.setId(report.getId());
        link.setTitle(report.getReportTitle());
        link.setTypeLabel(ClientLabelSupport.reportTypeLabel(report.getReportType()));
        link.setPublishTime(report.getPublishTime());
        link.setPath("/client/reports/" + report.getId());
        return link;
    }

    private List<FeeDetail> positionFees(WealthAccount account) {
        return feeDetailMapper.selectList(new LambdaQueryWrapper<FeeDetail>()
                .eq(FeeDetail::getAccountId, account.getId())
                .eq(FeeDetail::getProductId, account.getProductId())
                .orderByDesc(FeeDetail::getChargeDate)
                .orderByDesc(FeeDetail::getFeeDate)
                .last("LIMIT 12"));
    }

    private ClientFeeItemResponse toFeeItem(FeeDetail fee) {
        ClientFeeItemResponse response = new ClientFeeItemResponse();
        response.setFeeId(fee.getId());
        response.setFeeNo(StringUtils.hasText(fee.getFeeNo()) ? fee.getFeeNo() : "FEE" + fee.getId());
        response.setFeeType(fee.getFeeType());
        response.setFeeTypeLabel(ClientLabelSupport.feeTypeLabel(fee.getFeeType()));
        response.setProductId(fee.getProductId());
        PortfolioProduct product = productMapper.selectById(fee.getProductId());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setOrderId(fee.getOrderId());
        response.setCalculationBase(safe(fee.getCalculationBase()));
        response.setFeeRate(fee.getFeeRate());
        response.setFeeAmount(safe(fee.getFeeAmount()));
        response.setStatus(StringUtils.hasText(fee.getStatus()) ? fee.getStatus() : "CHARGED");
        response.setStatusLabel(ClientLabelSupport.feeStatusLabel(response.getStatus()));
        response.setChargeDate(fee.getChargeDate() == null ? fee.getFeeDate() : fee.getChargeDate());
        response.setDescription(StringUtils.hasText(fee.getFeeDescription()) ? fee.getFeeDescription() : fee.getRemark());
        return response;
    }

    private BigDecimal sumOrderAmount(Long orderId) {
        return safe(tradeOrderItemMapper.sumOrderAmount(orderId));
    }

    private BigDecimal sumConfirmedAmount(Long orderId) {
        return safe(deliveryOrderMapper.sumConfirmedAmount(orderId));
    }

    private WealthAccountAsset latestAsset(List<WealthAccountAsset> assets) {
        return assets == null || assets.isEmpty()
                ? null
                : assets.stream()
                .filter(item -> item.getAssetDate() != null)
                .max(Comparator.comparing(WealthAccountAsset::getAssetDate).thenComparing(WealthAccountAsset::getId))
                .orElse(assets.get(assets.size() - 1));
    }

    private BigDecimal latestNav(Long productId) {
        ProductPerformance performance = performanceMapper.selectOne(new LambdaQueryWrapper<ProductPerformance>()
                .eq(ProductPerformance::getProductId, productId)
                .gt(ProductPerformance::getNav, BigDecimal.ZERO)
                .le(ProductPerformance::getPerformanceDate, LocalDate.now())
                .orderByDesc(ProductPerformance::getPerformanceDate)
                .orderByDesc(ProductPerformance::getId)
                .last("LIMIT 1"));
        return performance == null ? BigDecimal.ZERO : safe(performance.getNav());
    }

    private BigDecimal sumPositions(List<AccountPosition> positions, Function<AccountPosition, BigDecimal> mapper) {
        return positions.stream().map(mapper).map(this::safe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal normalizedWeight(BigDecimal weight) {
        BigDecimal value = safe(weight);
        if (value.compareTo(BigDecimal.ONE) > 0) {
            return value.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
        }
        return value;
    }

    private BigDecimal percentWeight(BigDecimal weight) {
        return normalizedWeight(weight).multiply(BigDecimal.valueOf(100)).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return safe(numerator).multiply(BigDecimal.valueOf(100)).divide(denominator, 6, RoundingMode.HALF_UP);
    }

    private String assetType(String fundType) {
        return switch (ClientLabelSupport.normalize(fundType)) {
            case "BOND" -> "BOND";
            case "MONEY", "CASH" -> "MONEY";
            case "COMMODITY" -> "COMMODITY";
            case "QDII" -> "OVERSEAS";
            default -> "EQUITY";
        };
    }

    private BigDecimal maxDrawdown(List<ProductPerformance> performances) {
        BigDecimal peak = BigDecimal.ZERO;
        BigDecimal max = BigDecimal.ZERO;
        for (ProductPerformance item : performances) {
            BigDecimal nav = safe(item.getNav());
            if (nav.compareTo(peak) > 0) {
                peak = nav;
            }
            if (peak.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal drawdown = peak.subtract(nav).multiply(BigDecimal.valueOf(100)).divide(peak, 6, RoundingMode.HALF_UP);
                if (drawdown.compareTo(max) > 0) {
                    max = drawdown;
                }
            }
        }
        return max;
    }

    private BigDecimal volatility(List<ProductPerformance> performances) {
        List<BigDecimal> returns = performances.stream()
                .map(ProductPerformance::getDailyReturn)
                .filter(Objects::nonNull)
                .toList();
        if (returns.size() < 2) {
            return BigDecimal.ZERO;
        }
        double avg = returns.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
        double variance = returns.stream().mapToDouble(value -> Math.pow(value.doubleValue() - avg, 2)).sum() / (returns.size() - 1);
        return BigDecimal.valueOf(Math.sqrt(variance)).setScale(6, RoundingMode.HALF_UP);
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
