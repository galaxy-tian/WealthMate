package com.example.advisor.dashboard.service.impl;

import com.example.advisor.dashboard.dto.DashboardChartsResponse;
import com.example.advisor.dashboard.dto.DashboardSummaryResponse;
import com.example.advisor.dashboard.dto.MetricItemResponse;
import com.example.advisor.dashboard.dto.TrendItemResponse;
import com.example.advisor.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public DashboardSummaryResponse getSummary() {
        return DashboardSummaryResponse.builder()
                .runningStrategyCount(count("SELECT COUNT(*) FROM strategy WHERE status='ACTIVE'"))
                .pendingRebalanceTaskCount(count("SELECT COUNT(*) FROM rebalance_task WHERE status IN ('SUBMITTED','UNDER_REVIEW','PENDING_APPROVAL')"))
                .pendingErrorCount(count("SELECT COUNT(*) FROM error_trade_record WHERE handle_status NOT IN ('CLOSED','RESOLVED','IGNORED')"))
                .totalAccountAsset(jdbcTemplate.queryForObject("SELECT COALESCE(SUM(total_asset),0) FROM wealth_account WHERE is_test_data=0 AND status IN ('ACTIVE','OPEN')",BigDecimal.class))
                .lastOrderDate(lastOrderDate())
                .latestOrderCount(count("SELECT COUNT(*) FROM trade_order WHERE DATE(created_at)=(SELECT DATE(MAX(created_at)) FROM trade_order)"))
                .fundCount(count("SELECT COUNT(*) FROM fund"))
                .portfolioProductCount(count("SELECT COUNT(*) FROM portfolio_product"))
                .strategyCount(count("SELECT COUNT(*) FROM strategy"))
                .customerCount(count("SELECT COUNT(*) FROM customer"))
                .wealthAccountCount(count("SELECT COUNT(*) FROM wealth_account"))
                .tradeOrderCount(count("SELECT COUNT(*) FROM trade_order"))
                .todayTradeOrderCount(count("SELECT COUNT(*) FROM trade_order WHERE DATE(created_at) = CURDATE()"))
                .pendingApprovalProductCount(count("SELECT COUNT(*) FROM product_approval WHERE status='PENDING'"))
                .riskWarningCount(count("SELECT COUNT(*) FROM strategy_warning WHERE warning_status IN ('ACTIVE','PENDING','OPEN','ACKNOWLEDGED','PROCESSING')"))
                .failedDeliveryCount(count("SELECT COUNT(*) FROM delivery_order WHERE result = 'FAILED'"))
                .build();
    }

    @Override
    public DashboardChartsResponse getCharts() {
        return DashboardChartsResponse.builder()
                .accountAssetTrend(trendList("SELECT d.asset_date AS trend_date,SUM(x.total_asset) AS trend_value,NULL AS amount FROM (SELECT DISTINCT a.asset_date FROM wealth_account_asset a JOIN wealth_account w ON w.id=a.account_id WHERE w.is_test_data=0 AND w.status IN ('ACTIVE','OPEN') ORDER BY a.asset_date DESC LIMIT 30) d JOIN wealth_account w ON w.is_test_data=0 AND w.status IN ('ACTIVE','OPEN') JOIN wealth_account_asset x ON x.id=(SELECT b.id FROM wealth_account_asset b WHERE b.account_id=w.id AND b.asset_date<=d.asset_date ORDER BY b.asset_date DESC,b.id DESC LIMIT 1) GROUP BY d.asset_date ORDER BY d.asset_date DESC"))
                .strategyStatusDistribution(metricList("SELECT COALESCE(status,'UNKNOWN') AS code, COALESCE(status,'UNKNOWN') AS name, COUNT(*) AS metric_value FROM strategy GROUP BY status ORDER BY metric_value DESC,code"))
                .fundTypeDistribution(metricList("SELECT COALESCE(fund_type, 'UNKNOWN') AS code, COALESCE(fund_type, 'UNKNOWN') AS name, COUNT(*) AS metric_value FROM fund GROUP BY fund_type"))
                .productRiskLevelDistribution(metricList("SELECT COALESCE(risk_level, 'UNKNOWN') AS code, COALESCE(risk_level, 'UNKNOWN') AS name, COUNT(*) AS metric_value FROM portfolio_product GROUP BY risk_level"))
                .customerRiskLevelDistribution(metricList("SELECT COALESCE(risk_level, 'UNKNOWN') AS code, COALESCE(risk_level, 'UNKNOWN') AS name, COUNT(*) AS metric_value FROM customer GROUP BY risk_level"))
                .tradeStatusDistribution(metricList("SELECT COALESCE(status, 'UNKNOWN') AS code, COALESCE(status, 'UNKNOWN') AS name, COUNT(*) AS metric_value FROM trade_order GROUP BY status"))
                .recentTradeCountTrend(tradeCountTrend())
                .recentTradeAmountTrend(tradeAmountTrend())
                .productPerformanceTrend(trendList("SELECT performance_date AS trend_date, AVG(nav) AS trend_value, AVG(cumulative_return) AS amount FROM product_performance GROUP BY performance_date ORDER BY performance_date DESC LIMIT 30"))
                .warningTrend(trendList("SELECT DATE(created_at) AS trend_date, COUNT(*) AS trend_value, NULL AS amount FROM strategy_warning GROUP BY DATE(created_at) ORDER BY trend_date DESC LIMIT 30"))
                .build();
    }

    private LocalDate lastOrderDate() {
        return jdbcTemplate.queryForObject("SELECT COALESCE(DATE(MAX(created_at)),CURRENT_DATE) FROM trade_order",LocalDate.class);
    }

    private long count(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }

    private List<MetricItemResponse> metricList(String sql) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new MetricItemResponse(
                rs.getString("name"),
                rs.getString("code"),
                rs.getBigDecimal("metric_value") == null ? BigDecimal.ZERO : rs.getBigDecimal("metric_value")
        ));
    }

    private List<TrendItemResponse> tradeCountTrend() {
        String sql = "SELECT DATE(created_at) AS trend_date, COUNT(*) AS trend_value, NULL AS amount "
                + "FROM trade_order WHERE created_at >= ? "
                + "GROUP BY DATE(created_at)";
        return fillSevenDayTrend(sql, Date.valueOf(lastOrderDate().minusDays(6)));
    }

    private List<TrendItemResponse> tradeAmountTrend() {
        String sql = "SELECT DATE(o.created_at) AS trend_date, COALESCE(SUM(i.amount), 0) AS trend_value, COALESCE(SUM(i.amount), 0) AS amount "
                + "FROM trade_order o LEFT JOIN trade_order_item i ON i.order_id = o.id "
                + "WHERE o.created_at >= ? GROUP BY DATE(o.created_at)";
        return fillSevenDayTrend(sql, Date.valueOf(lastOrderDate().minusDays(6)));
    }

    private List<TrendItemResponse> fillSevenDayTrend(String sql, Object... args) {
        Map<LocalDate, TrendItemResponse> existing = jdbcTemplate.query(sql, ps -> {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
        }, rs -> {
            java.util.LinkedHashMap<LocalDate, TrendItemResponse> map = new java.util.LinkedHashMap<>();
            while (rs.next()) {
                TrendItemResponse item = toTrendItem(rs.getObject("trend_date"), rs.getBigDecimal("trend_value"), rs.getBigDecimal("amount"));
                map.put(item.getDate(), item);
            }
            return map;
        });
        List<TrendItemResponse> result = new ArrayList<>();
        LocalDate start = lastOrderDate().minusDays(6);
        for (int i = 0; i < 7; i++) {
            LocalDate date = start.plusDays(i);
            result.add(existing.getOrDefault(date, new TrendItemResponse(date, BigDecimal.ZERO, BigDecimal.ZERO)));
        }
        return result;
    }

    private List<TrendItemResponse> trendList(String sql) {
        return jdbcTemplate.query(sql, (rs, rowNum) ->
                toTrendItem(rs.getObject("trend_date"), rs.getBigDecimal("trend_value"), rs.getBigDecimal("amount")));
    }

    private TrendItemResponse toTrendItem(Object dateObject, BigDecimal value, BigDecimal amount) {
        LocalDate date;
        if (dateObject instanceof Date sqlDate) {
            date = sqlDate.toLocalDate();
        } else if (dateObject instanceof java.sql.Timestamp timestamp) {
            date = timestamp.toLocalDateTime().toLocalDate();
        } else if (dateObject instanceof LocalDate localDate) {
            date = localDate;
        } else {
            date = dateObject == null ? LocalDate.now() : LocalDate.parse(dateObject.toString());
        }
        return new TrendItemResponse(date, value == null ? BigDecimal.ZERO : value, amount == null ? BigDecimal.ZERO : amount);
    }
}
