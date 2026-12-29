package com.example.advisor.ai.support;

import com.example.advisor.ai.dto.PortfolioAssetAllocationItem;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.dto.PortfolioHoldingSummary;
import com.example.advisor.client.service.ClientLabelSupport;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class PortfolioDiagnosisCalculator {

    public static final BigDecimal SINGLE_HOLDING_CONCENTRATION_THRESHOLD = new BigDecimal("30.000000");
    public static final BigDecimal TOP_THREE_CONCENTRATION_THRESHOLD = new BigDecimal("70.000000");

    public BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        return safe(numerator).multiply(BigDecimal.valueOf(100)).divide(denominator, 6, RoundingMode.HALF_UP);
    }

    public BigDecimal nullablePercent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return safe(numerator).multiply(BigDecimal.valueOf(100)).divide(denominator, 6, RoundingMode.HALF_UP);
    }

    public BigDecimal floatingProfitLoss(BigDecimal marketValue, BigDecimal costAmount) {
        return safe(marketValue).subtract(safe(costAmount)).setScale(6, RoundingMode.HALF_UP);
    }

    public PortfolioDiagnosisResponse.Concentration concentration(List<PortfolioHoldingSummary> holdings) {
        PortfolioDiagnosisResponse.Concentration concentration = new PortfolioDiagnosisResponse.Concentration();
        List<BigDecimal> weights = holdings.stream()
                .map(PortfolioHoldingSummary::getWeight)
                .map(this::safe)
                .sorted(Comparator.reverseOrder())
                .toList();
        concentration.setMaxSingleHoldingWeight(weights.stream().findFirst()
                .orElse(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP));
        concentration.setTopThreeHoldingWeight(weights.stream()
                .limit(3)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(6, RoundingMode.HALF_UP));
        return concentration;
    }

    public List<PortfolioAssetAllocationItem> assetAllocation(List<HoldingAllocationSource> sources, BigDecimal totalMarketValue) {
        Map<String, BigDecimal> grouped = new LinkedHashMap<>();
        for (HoldingAllocationSource source : sources) {
            String category = ClientLabelSupport.assetTypeLabel(assetType(source.fundType()));
            grouped.merge(category, safe(source.marketValue()), BigDecimal::add);
        }
        List<PortfolioAssetAllocationItem> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : grouped.entrySet()) {
            PortfolioAssetAllocationItem item = new PortfolioAssetAllocationItem();
            item.setCategory(entry.getKey());
            item.setMarketValue(entry.getValue().setScale(6, RoundingMode.HALF_UP));
            item.setWeight(percent(entry.getValue(), totalMarketValue));
            result.add(item);
        }
        return result;
    }

    public List<PortfolioDiagnosisWarning> concentrationWarnings(PortfolioDiagnosisResponse.Concentration concentration) {
        List<PortfolioDiagnosisWarning> warnings = new ArrayList<>();
        if (safe(concentration.getMaxSingleHoldingWeight()).compareTo(SINGLE_HOLDING_CONCENTRATION_THRESHOLD) > 0) {
            warnings.add(new PortfolioDiagnosisWarning(
                    "SINGLE_HOLDING_CONCENTRATION",
                    "MEDIUM",
                    "单一持仓权重为 " + concentration.getMaxSingleHoldingWeight().setScale(2, RoundingMode.HALF_UP)
                            + "%，超过当前诊断阈值 "
                            + SINGLE_HOLDING_CONCENTRATION_THRESHOLD.setScale(2, RoundingMode.HALF_UP) + "%"
            ));
        }
        if (safe(concentration.getTopThreeHoldingWeight()).compareTo(TOP_THREE_CONCENTRATION_THRESHOLD) > 0) {
            warnings.add(new PortfolioDiagnosisWarning(
                    "TOP_THREE_CONCENTRATION",
                    "MEDIUM",
                    "前三大持仓权重合计为 " + concentration.getTopThreeHoldingWeight().setScale(2, RoundingMode.HALF_UP)
                            + "%，超过当前诊断阈值 "
                            + TOP_THREE_CONCENTRATION_THRESHOLD.setScale(2, RoundingMode.HALF_UP) + "%"
            ));
        }
        return warnings;
    }

    public String assetType(String fundType) {
        String normalized = ClientLabelSupport.normalize(fundType);
        if (List.of("INDEX", "STOCK", "EQUITY", "MIXED", "FOF").contains(normalized)) {
            return "EQUITY";
        }
        if ("BOND".equals(normalized) || "FIXED_INCOME".equals(normalized)) {
            return "BOND";
        }
        if ("MONEY".equals(normalized) || "CASH".equals(normalized) || "MONEY_MARKET".equals(normalized)) {
            return "MONEY";
        }
        if ("COMMODITY".equals(normalized)) {
            return "COMMODITY";
        }
        if ("QDII".equals(normalized) || "OVERSEAS".equals(normalized)) {
            return "OVERSEAS";
        }
        return "OTHER";
    }

    public record HoldingAllocationSource(String fundType, BigDecimal marketValue) {
    }
}
