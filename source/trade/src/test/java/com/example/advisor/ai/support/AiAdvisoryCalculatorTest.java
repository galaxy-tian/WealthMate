package com.example.advisor.ai.support;

import com.example.advisor.ai.dto.StrategyAdviceResult;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.suitability.support.RiskLevelComparator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AiAdvisoryCalculatorTest {

    private final AiAdvisoryCalculator calculator = new AiAdvisoryCalculator(new RiskLevelComparator());

    @Test
    void calculatesReturnAndMaxDrawdownFromNavHistory() {
        List<FundNav> navs = List.of(
                nav("2026-01-01T00:00:00", "1.0000", null),
                nav("2026-02-01T00:00:00", "1.2000", null),
                nav("2026-03-01T00:00:00", "0.9000", null),
                nav("2026-04-01T00:00:00", "1.1000", null));

        assertEquals(new BigDecimal("10.000000"), calculator.periodReturn(navs, 90));
        assertEquals(new BigDecimal("-25.000000"), calculator.maxDrawdown(navs));
    }

    @Test
    void missingHistoryReturnsNullInsteadOfZero() {
        assertNull(calculator.periodReturn(List.of(nav("2026-01-01T00:00:00", "1.0000", null)), 30));
        assertNull(calculator.annualizedVolatility(List.of()));
    }

    @Test
    void strategyRangesComeFromRiskLevelRules() {
        List<StrategyAdviceResult.TargetRange> ranges = calculator.targetRanges("C3");

        assertEquals("权益类", ranges.get(0).getAssetClass());
        assertEquals(new BigDecimal("20.000000"), ranges.get(0).getLower());
        assertEquals(new BigDecimal("35.000000"), ranges.get(0).getUpper());
    }

    private FundNav nav(String dateTime, String nav, String dailyGrowthRate) {
        FundNav item = new FundNav();
        item.setNavDate(LocalDateTime.parse(dateTime));
        item.setNav(new BigDecimal(nav));
        if (dailyGrowthRate != null) {
            item.setDailyGrowthRate(new BigDecimal(dailyGrowthRate));
        }
        return item;
    }
}
