package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.dto.PortfolioAssetAllocationItem;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.dto.PortfolioHoldingSummary;
import com.example.advisor.ai.dto.PortfolioRiskSummary;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.ai.support.PortfolioDiagnosisCalculator;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.suitability.support.RiskLevelComparator;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.dto.WealthAccountResponse;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.service.WealthAccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PortfolioDiagnosisServiceImpl implements PortfolioDiagnosisService {

    private final ClientIdentityResolver clientIdentityResolver;
    private final WealthAccountService wealthAccountService;
    private final AccountLedgerService accountLedgerService;
    private final PortfolioProductService portfolioProductService;
    private final AiRiskContextService riskContextService;
    private final RiskLevelComparator riskLevelComparator;
    private final PortfolioDiagnosisCalculator calculator;

    @Override
    public PortfolioDiagnosisResponse diagnose(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        return diagnose(client);
    }

    @Override
    public PortfolioDiagnosisResponse diagnose(AuthenticatedClient client) {
        long startedNanos = System.nanoTime();
        PortfolioDiagnosisResponse response = new PortfolioDiagnosisResponse();
        response.setDataTime(OffsetDateTime.now());

        AiRiskContext riskContext = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
        String customerRiskLevel = riskContext == null ? null : riskContext.getRiskLevel();
        List<WealthAccountResponse> accounts = wealthAccountService.listByCustomer(client.getCustomerId());
        List<AccountContext> accountContexts = accounts.stream()
                .map(account -> loadAccountContext(account, response.getDataQualityWarnings()))
                .toList();

        List<AccountPositionContext> positions = accountContexts.stream()
                .flatMap(context -> context.positions().stream()
                        .map(position -> new AccountPositionContext(context, position)))
                .toList();
        BigDecimal totalPositionMarketValue = positions.stream()
                .map(AccountPositionContext::marketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCostAmount = positions.stream()
                .map(AccountPositionContext::costAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        fillAccountSummary(response.getAccountSummary(), accountContexts, positions, totalPositionMarketValue, totalCostAmount,
                response.getDataQualityWarnings());
        response.setHoldings(buildHoldings(positions, totalPositionMarketValue, response.getWarnings(), response.getDataQualityWarnings()));
        response.setAssetAllocation(buildAssetAllocation(positions, totalPositionMarketValue, response.getDataQualityWarnings()));
        response.setConcentration(calculator.concentration(response.getHoldings()));
        response.getWarnings().addAll(calculator.concentrationWarnings(response.getConcentration()));
        response.setRiskSummary(buildRiskSummary(customerRiskLevel, accountContexts, positions, response.getWarnings()));

        if (response.getHoldings().isEmpty()) {
            addWarning(response.getWarnings(), "NO_POSITION", "LOW", "当前客户暂无可诊断持仓。");
        }

        log.info("portfolio diagnosis facts generated: costMs={}, holdings={}, warnings={}",
                (System.nanoTime() - startedNanos) / 1_000_000L,
                response.getHoldings().size(), response.getWarnings().size());
        return response;
    }

    private AccountContext loadAccountContext(WealthAccountResponse account, List<String> dataQualityWarnings) {
        WealthAccountAsset latestAsset = latestAsset(account.getWealthAccountId());
        List<AccountPositionResponse> positions = account.getWealthAccountId() == null
                ? List.of()
                : wealthAccountService.listPositions(account.getWealthAccountId());
        PortfolioProductDetailResponse product = loadProductDetail(account, dataQualityWarnings);
        Map<Long, PortfolioHoldingResponse> holdingMap = product == null || CollectionUtils.isEmpty(product.getHoldings())
                ? Map.of()
                : product.getHoldings().stream()
                .filter(item -> item.getFundId() != null)
                .collect(Collectors.toMap(PortfolioHoldingResponse::getFundId, item -> item, (left, right) -> left, LinkedHashMap::new));
        return new AccountContext(account, latestAsset, positions, product, holdingMap);
    }

    private WealthAccountAsset latestAsset(Long accountId) {
        if (accountId == null) {
            return null;
        }
        PageResult<WealthAccountAsset> result = accountLedgerService.searchAssets(accountId, 1, 1);
        return result.getRecords().isEmpty() ? null : result.getRecords().get(0);
    }

    private PortfolioProductDetailResponse loadProductDetail(WealthAccountResponse account, List<String> dataQualityWarnings) {
        if (account.getProductId() == null) {
            dataQualityWarnings.add("账户缺少关联组合产品，无法补充产品风险和资产分类。");
            return null;
        }
        try {
            return portfolioProductService.getProductDetail(account.getProductId());
        } catch (BusinessException ex) {
            dataQualityWarnings.add("组合产品信息不可用，无法补充产品风险和资产分类。");
            return null;
        }
    }

    private void fillAccountSummary(PortfolioDiagnosisResponse.AccountSummary summary,
                                    List<AccountContext> accounts,
                                    List<AccountPositionContext> positions,
                                    BigDecimal totalPositionMarketValue,
                                    BigDecimal totalCostAmount,
                                    List<String> dataQualityWarnings) {
        BigDecimal availableCash = accounts.stream()
                .map(AccountContext::availableCash)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalAsset = accounts.stream()
                .map(AccountContext::totalAsset)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAsset.compareTo(BigDecimal.ZERO) == 0) {
            totalAsset = availableCash.add(totalPositionMarketValue);
        }
        BigDecimal floatingProfitLoss = positions.stream()
                .map(AccountPositionContext::floatingProfitLoss)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(6, RoundingMode.HALF_UP);

        summary.setTotalAsset(totalAsset.setScale(6, RoundingMode.HALF_UP));
        summary.setAvailableCash(availableCash.setScale(6, RoundingMode.HALF_UP));
        summary.setPositionMarketValue(totalPositionMarketValue.setScale(6, RoundingMode.HALF_UP));
        summary.setHoldingCount(positions.size());
        summary.setTotalFloatingProfitLoss(floatingProfitLoss);
        BigDecimal totalReturnRate = calculator.nullablePercent(floatingProfitLoss, totalCostAmount);
        summary.setTotalReturnRate(totalReturnRate);
        if (!positions.isEmpty() && totalReturnRate == null) {
            dataQualityWarnings.add("持仓成本基数缺失或为零，无法可靠计算总收益率。");
        }
    }

    private List<PortfolioHoldingSummary> buildHoldings(List<AccountPositionContext> positions,
                                                        BigDecimal totalPositionMarketValue,
                                                        List<PortfolioDiagnosisWarning> warnings,
                                                        List<String> dataQualityWarnings) {
        List<PortfolioHoldingSummary> result = new ArrayList<>();
        boolean incompletePositionData = false;
        boolean missingRisk = false;
        for (AccountPositionContext item : positions) {
            AccountPositionResponse position = item.position();
            PortfolioHoldingResponse metadata = item.holdingMetadata();
            PortfolioHoldingSummary summary = new PortfolioHoldingSummary();
            summary.setProductName(position.getFundName());
            summary.setProductType(metadata == null ? null : ClientLabelSupport.fundTypeLabel(metadata.getFundType()));
            summary.setProductRiskLevel(metadata == null || metadata.getRiskLevel() == null ? null : "R" + metadata.getRiskLevel());
            summary.setMarketValue(item.marketValue().setScale(6, RoundingMode.HALF_UP));
            summary.setWeight(calculator.percent(item.marketValue(), totalPositionMarketValue));
            summary.setFloatingProfitLoss(item.floatingProfitLoss());
            BigDecimal returnRate = calculator.nullablePercent(item.floatingProfitLoss(), item.costAmount());
            summary.setReturnRate(returnRate);
            if (position.getMarketValue() == null || position.getCostAmount() == null || returnRate == null) {
                incompletePositionData = true;
            }
            if (metadata == null || metadata.getRiskLevel() == null) {
                missingRisk = true;
            }
            result.add(summary);
        }
        if (incompletePositionData) {
            addWarning(warnings, "INCOMPLETE_POSITION_DATA", "LOW", "部分持仓缺少市值或成本数据，相关收益率可能无法计算。");
            dataQualityWarnings.add("部分持仓缺少市值或成本数据。");
        }
        if (missingRisk && !positions.isEmpty()) {
            dataQualityWarnings.add("部分持仓缺少基金风险等级或不在组合标准持仓中。");
        }
        return result;
    }

    private List<PortfolioAssetAllocationItem> buildAssetAllocation(List<AccountPositionContext> positions,
                                                                    BigDecimal totalPositionMarketValue,
                                                                    List<String> dataQualityWarnings) {
        boolean missingFundType = positions.stream()
                .map(AccountPositionContext::holdingMetadata)
                .anyMatch(metadata -> metadata == null || !StringUtils.hasText(metadata.getFundType()));
        if (missingFundType && !positions.isEmpty()) {
            dataQualityWarnings.add("部分持仓缺少基金类型，资产类别已归入其他资产。");
        }
        List<PortfolioDiagnosisCalculator.HoldingAllocationSource> sources = positions.stream()
                .map(position -> new PortfolioDiagnosisCalculator.HoldingAllocationSource(
                        position.holdingMetadata() == null ? null : position.holdingMetadata().getFundType(),
                        position.marketValue()))
                .toList();
        return calculator.assetAllocation(sources, totalPositionMarketValue);
    }

    private PortfolioRiskSummary buildRiskSummary(String customerRiskLevel,
                                                  List<AccountContext> accountContexts,
                                                  List<AccountPositionContext> positions,
                                                  List<PortfolioDiagnosisWarning> warnings) {
        PortfolioRiskSummary riskSummary = new PortfolioRiskSummary();
        riskSummary.setCustomerRiskLevel(customerRiskLevel);
        Set<Long> effectiveProductIds = positions.stream()
                .map(item -> item.accountContext().account().getProductId())
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<String> productRiskLevels = accountContexts.stream()
                .filter(context -> effectiveProductIds.contains(context.account().getProductId()))
                .map(AccountContext::productRiskLevel)
                .filter(StringUtils::hasText)
                .toList();
        boolean hasMissingProductRisk = accountContexts.stream()
                .filter(context -> effectiveProductIds.contains(context.account().getProductId()))
                .anyMatch(context -> !StringUtils.hasText(context.productRiskLevel())
                        || !riskLevelComparator.supports(context.productRiskLevel()));

        String portfolioRiskLevel = null;
        for (String productRiskLevel : productRiskLevels) {
            portfolioRiskLevel = portfolioRiskLevel == null
                    ? productRiskLevel
                    : riskLevelComparator.higher(portfolioRiskLevel, productRiskLevel);
        }
        riskSummary.setPortfolioRiskLevel(portfolioRiskLevel);

        if (!StringUtils.hasText(customerRiskLevel) || !riskLevelComparator.supports(customerRiskLevel)) {
            riskSummary.setMatched(null);
            riskSummary.setReason("客户风险测评结果缺失或无法识别。");
            addWarning(warnings, "MISSING_RISK_PROFILE", "MEDIUM", "客户风险测评结果缺失或无法识别。");
            return riskSummary;
        }
        if (positions.isEmpty()) {
            riskSummary.setMatched(null);
            riskSummary.setReason("当前无持仓产品，无法进行风险匹配。");
            return riskSummary;
        }
        if (hasMissingProductRisk || !StringUtils.hasText(portfolioRiskLevel)) {
            riskSummary.setMatched(null);
            riskSummary.setReason("部分持仓产品风险等级缺失或无法识别。");
            addWarning(warnings, "MISSING_PRODUCT_RISK", "MEDIUM", "部分持仓产品风险等级缺失或无法识别。");
            return riskSummary;
        }
        boolean matched = riskLevelComparator.matches(customerRiskLevel, portfolioRiskLevel);
        riskSummary.setMatched(matched);
        if (matched) {
            riskSummary.setReason("当前持仓产品风险等级未超过客户风险承受能力。");
        } else {
            riskSummary.setReason("当前持仓产品中存在高于客户风险承受能力的风险等级。");
            addWarning(warnings, "RISK_LEVEL_MISMATCH", "HIGH", "当前持仓产品中存在高于客户风险承受能力的风险等级。");
        }
        return riskSummary;
    }

    private void addWarning(List<PortfolioDiagnosisWarning> warnings, String code, String level, String message) {
        boolean exists = warnings.stream().anyMatch(warning -> code.equals(warning.getCode()));
        if (!exists) {
            warnings.add(new PortfolioDiagnosisWarning(code, level, message));
        }
    }

    private record AccountContext(
            WealthAccountResponse account,
            WealthAccountAsset latestAsset,
            List<AccountPositionResponse> positions,
            PortfolioProductDetailResponse product,
            Map<Long, PortfolioHoldingResponse> holdingMap
    ) {
        private BigDecimal totalAsset() {
            if (latestAsset != null && latestAsset.getTotalAsset() != null) {
                return latestAsset.getTotalAsset();
            }
            return account.getTotalAsset() == null ? BigDecimal.ZERO : account.getTotalAsset();
        }

        private BigDecimal availableCash() {
            if (latestAsset != null && latestAsset.getAvailableAmount() != null) {
                return latestAsset.getAvailableAmount();
            }
            return account.getAvailableCash() == null ? BigDecimal.ZERO : account.getAvailableCash();
        }

        private String productRiskLevel() {
            return product == null ? null : product.getRiskLevel();
        }
    }

    private record AccountPositionContext(AccountContext accountContext, AccountPositionResponse position) {
        private PortfolioHoldingResponse holdingMetadata() {
            return accountContext.holdingMap().get(position.getFundId());
        }

        private BigDecimal marketValue() {
            return position.getMarketValue() == null ? BigDecimal.ZERO : position.getMarketValue();
        }

        private BigDecimal costAmount() {
            return position.getCostAmount() == null ? BigDecimal.ZERO : position.getCostAmount();
        }

        private BigDecimal floatingProfitLoss() {
            return marketValue().subtract(costAmount()).setScale(6, RoundingMode.HALF_UP);
        }
    }
}
