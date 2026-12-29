package com.example.advisor.suitability.support;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.OptionalInt;

@Component
public class RiskLevelComparator {

    private static final Map<String, Integer> RISK_ORDER = Map.ofEntries(
            Map.entry("LOW", 1),
            Map.entry("MEDIUM_LOW", 2),
            Map.entry("MEDIUM", 3),
            Map.entry("MEDIUM_HIGH", 4),
            Map.entry("HIGH", 5),
            Map.entry("1", 1),
            Map.entry("2", 2),
            Map.entry("3", 3),
            Map.entry("4", 4),
            Map.entry("5", 5),
            Map.entry("R1", 1),
            Map.entry("R2", 2),
            Map.entry("R3", 3),
            Map.entry("R4", 4),
            Map.entry("R5", 5),
            Map.entry("C1", 1),
            Map.entry("C2", 2),
            Map.entry("C3", 3),
            Map.entry("C4", 4),
            Map.entry("C5", 5)
    );

    public boolean supports(String riskLevel) {
        return riskValue(riskLevel).isPresent();
    }

    public OptionalInt riskValue(String riskLevel) {
        if (!StringUtils.hasText(riskLevel)) {
            return OptionalInt.empty();
        }
        Integer value = RISK_ORDER.get(riskLevel.trim().toUpperCase());
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }

    public boolean matches(String customerRiskLevel, String productRiskLevel) {
        OptionalInt customerValue = riskValue(customerRiskLevel);
        OptionalInt productValue = riskValue(productRiskLevel);
        return customerValue.isPresent()
                && productValue.isPresent()
                && customerValue.getAsInt() >= productValue.getAsInt();
    }

    public String higher(String left, String right) {
        OptionalInt leftValue = riskValue(left);
        OptionalInt rightValue = riskValue(right);
        if (leftValue.isEmpty()) {
            return rightValue.isPresent() ? right : left;
        }
        if (rightValue.isEmpty()) {
            return left;
        }
        return leftValue.getAsInt() >= rightValue.getAsInt() ? left : right;
    }
}
