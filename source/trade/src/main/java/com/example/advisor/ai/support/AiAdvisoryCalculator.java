package com.example.advisor.ai.support;

import com.example.advisor.ai.dto.StrategyAdviceResult;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.suitability.support.RiskLevelComparator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;

@Component
public class AiAdvisoryCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TRADING_DAYS_PER_YEAR_SQRT = BigDecimal.valueOf(Math.sqrt(252));

    private final RiskLevelComparator riskLevelComparator;

    public AiAdvisoryCalculator(RiskLevelComparator riskLevelComparator) {
        this.riskLevelComparator = riskLevelComparator;
    }

    public BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return safe(numerator).multiply(HUNDRED).divide(denominator, 6, RoundingMode.HALF_UP);
    }

    public BigDecimal median(List<BigDecimal> values) {
        List<BigDecimal> sorted = values.stream()
                .filter(value -> value != null)
                .sorted()
                .toList();
        if (sorted.isEmpty()) {
            return null;
        }
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return scale(sorted.get(middle));
        }
        return scale(sorted.get(middle - 1).add(sorted.get(middle)).divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP));
    }

    public BigDecimal dispersion(List<BigDecimal> values) {
        List<BigDecimal> sorted = values.stream()
                .filter(value -> value != null)
                .sorted()
                .toList();
        if (sorted.size() < 4) {
            return null;
        }
        BigDecimal q1 = sorted.get(sorted.size() / 4);
        BigDecimal q3 = sorted.get(sorted.size() * 3 / 4);
        return scale(q3.subtract(q1));
    }

    public BigDecimal periodReturn(List<FundNav> navsAsc, int days) {
        List<FundNavPoint> points = navPoints(navsAsc);
        if (points.size() < 2) {
            return null;
        }
        FundNavPoint latest = points.get(points.size() - 1);
        LocalDate targetDate = latest.date().minusDays(days);
        FundNavPoint start = points.stream()
                .filter(point -> !point.date().isAfter(targetDate))
                .max(Comparator.comparing(FundNavPoint::date))
                .orElse(null);
        if (start == null || start.value().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return scale(latest.value().subtract(start.value()).multiply(HUNDRED)
                .divide(start.value(), 6, RoundingMode.HALF_UP));
    }

    public BigDecimal annualizedVolatility(List<FundNav> navsAsc) {
        List<BigDecimal> dailyReturns = navsAsc.stream()
                .map(FundNav::getDailyGrowthRate)
                .filter(value -> value != null)
                .toList();
        if (dailyReturns.size() < 20) {
            return null;
        }
        BigDecimal mean = dailyReturns.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(dailyReturns.size()), 12, RoundingMode.HALF_UP);
        BigDecimal variance = dailyReturns.stream()
                .map(value -> value.subtract(mean).multiply(value.subtract(mean)))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(dailyReturns.size() - 1L), 12, RoundingMode.HALF_UP);
        double std = Math.sqrt(variance.doubleValue());
        return scale(BigDecimal.valueOf(std).multiply(TRADING_DAYS_PER_YEAR_SQRT));
    }

    public BigDecimal maxDrawdown(List<FundNav> navsAsc) {
        List<FundNavPoint> points = navPoints(navsAsc);
        if (points.size() < 2) {
            return null;
        }
        BigDecimal peak = points.get(0).value();
        BigDecimal maxDrawdown = BigDecimal.ZERO;
        for (FundNavPoint point : points) {
            if (point.value().compareTo(peak) > 0) {
                peak = point.value();
            }
            if (peak.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal drawdown = point.value().subtract(peak).multiply(HUNDRED)
                    .divide(peak, 6, RoundingMode.HALF_UP);
            if (drawdown.compareTo(maxDrawdown) < 0) {
                maxDrawdown = drawdown;
            }
        }
        return scale(maxDrawdown);
    }

    public int riskValue(String riskLevel) {
        OptionalInt value = riskLevelComparator.riskValue(riskLevel);
        return value.orElse(0);
    }

    public boolean riskMatches(String officialRiskLevel, String portfolioRiskLevel) {
        return riskLevelComparator.matches(officialRiskLevel, portfolioRiskLevel);
    }

    public List<StrategyAdviceResult.TargetRange> targetRanges(String riskLevel) {
        int value = Math.max(1, Math.min(5, riskValue(riskLevel)));
        List<StrategyAdviceResult.TargetRange> ranges = new ArrayList<>();
        switch (value) {
            case 1 -> {
                ranges.add(range("权益类", "0", "10"));
                ranges.add(range("固收类", "60", "80"));
                ranges.add(range("现金及货币类", "15", "30"));
                ranges.add(range("其他类", "0", "5"));
            }
            case 2 -> {
                ranges.add(range("权益类", "10", "20"));
                ranges.add(range("固收类", "55", "75"));
                ranges.add(range("现金及货币类", "10", "25"));
                ranges.add(range("其他类", "0", "10"));
            }
            case 4 -> {
                ranges.add(range("权益类", "35", "55"));
                ranges.add(range("固收类", "30", "50"));
                ranges.add(range("现金及货币类", "5", "15"));
                ranges.add(range("其他类", "0", "15"));
            }
            case 5 -> {
                ranges.add(range("权益类", "50", "75"));
                ranges.add(range("固收类", "15", "35"));
                ranges.add(range("现金及货币类", "5", "10"));
                ranges.add(range("其他类", "0", "20"));
            }
            default -> {
                ranges.add(range("权益类", "20", "35"));
                ranges.add(range("固收类", "45", "65"));
                ranges.add(range("现金及货币类", "10", "20"));
                ranges.add(range("其他类", "0", "10"));
            }
        }
        return ranges;
    }

    public BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(6, RoundingMode.HALF_UP);
    }

    private StrategyAdviceResult.TargetRange range(String assetClass, String lower, String upper) {
        StrategyAdviceResult.TargetRange range = new StrategyAdviceResult.TargetRange();
        range.setAssetClass(assetClass);
        range.setLower(new BigDecimal(lower).setScale(6, RoundingMode.HALF_UP));
        range.setUpper(new BigDecimal(upper).setScale(6, RoundingMode.HALF_UP));
        return range;
    }

    private List<FundNavPoint> navPoints(List<FundNav> navsAsc) {
        return navsAsc.stream()
                .filter(nav -> nav != null && nav.getNavDate() != null)
                .map(nav -> new FundNavPoint(
                        nav.getNavDate().toLocalDate(),
                        nav.getAccumulatedNav() != null ? nav.getAccumulatedNav() : nav.getNav()))
                .filter(point -> point.value() != null && point.value().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(FundNavPoint::date))
                .toList();
    }

    private record FundNavPoint(LocalDate date, BigDecimal value) {
    }
}
