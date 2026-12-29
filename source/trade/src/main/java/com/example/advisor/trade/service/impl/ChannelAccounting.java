package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Read models for the channel drawer. Neither estimates nor reported amounts are ledger entries. */
@Component
@RequiredArgsConstructor
class ChannelAccounting {
    private final JdbcTemplate db;
    private final TradeOrderMapper orders;
    private final PortfolioProductRuleMapper rules;
    private final FundCharges charges;

    record Line(String deliveryNo, String direction, BigDecimal amount, BigDecimal shares, BigDecimal fee) {}
    record ExceptionItem(String errorNo, String fundCode, String direction, BigDecimal failedAmount,
                         BigDecimal failedShare, String status) {}
    record Settlement(List<Line> lines, List<ExceptionItem> exceptions, BigDecimal saleAmount, BigDecimal netProceeds) {}
    record NavGap(String fundCode, LocalDate latestDate) {}

    Settlement settlement(long orderId, BigDecimal actualFee) {
        // Application-level subscription fees have no per-delivery allocation. Don't invent one.
        var lines = db.query("""
            SELECT d.delivery_no,d.direction,d.confirmed_amount,d.confirmed_share,
                CASE WHEN o.source_type='CLIENT_PURCHASE' THEN NULL ELSE
                    COALESCE((SELECT SUM(f.fee_amount) FROM fee_detail f
                        WHERE f.trade_order_id=d.order_id AND f.account_id=o.wealth_account_id
                          AND f.delivery_order_id=d.id AND f.status IN ('DEBITED','REFUNDED')),0) END
            FROM delivery_order d JOIN trade_order o ON o.id=d.order_id AND o.wealth_account_id=d.wealth_account_id
            WHERE d.order_id=? AND d.result IN ('SUCCESS','PARTIAL_SUCCESS','FAILED') ORDER BY d.id
            """, (rs,n) -> new Line(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getBigDecimal(4),
                rs.getBigDecimal(5)), orderId);
        var errors = db.query("""
            SELECT e.error_no,f.fund_code,d.direction,e.failed_amount,e.failed_share,e.handle_status
            FROM error_trade_record e JOIN delivery_order d ON d.id=e.settlement_id AND d.order_id=e.order_id
            JOIN fund f ON f.id=d.fund_id WHERE e.order_id=? ORDER BY e.id
            """, (rs,n) -> new ExceptionItem(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getString(6)), orderId);
        return summarize(lines, errors, actualFee);
    }

    static Settlement summarize(List<Line> lines, List<ExceptionItem> errors, BigDecimal fee) {
        // A mixed rebalance also spends money on purchases; it is not a net redemption.
        if (lines.isEmpty() || lines.stream().anyMatch(l -> !Set.of("SELL", "REDEEM").contains(l.direction()) || l.amount()==null))
            return new Settlement(lines, errors, null, null);
        var gross = lines.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return gross.signum() > 0 ? new Settlement(lines, errors, gross, gross.subtract(fee))
                                  : new Settlement(lines, errors, null, null);
    }

    List<NavGap> navGaps(long orderId, ChannelReport report) {
        var expected = report.items().stream().filter(l -> !"FAILED".equals(l.result()))
                .map(ChannelReport.Leg::fundCode).collect(Collectors.toSet());
        return db.query("""
            SELECT DISTINCT f.fund_code,(SELECT MAX(n.nav_date) FROM fund_nav n WHERE n.fund_id=d.fund_id AND n.nav IS NOT NULL)
            FROM delivery_order d JOIN fund f ON f.id=d.fund_id
            WHERE d.order_id=? AND NOT EXISTS (SELECT 1 FROM fund_nav n WHERE n.fund_id=d.fund_id AND n.nav_date=? AND n.nav IS NOT NULL)
            """, (rs,n) -> new NavGap(rs.getString(1), rs.getObject(2, LocalDate.class)), orderId, report.tradeDate())
                .stream().filter(gap -> expected.contains(gap.fundCode())).toList();
    }

    private record Target(String number, long fund) {}
    Map<String, BigDecimal> estimate(long id, ChannelReport report) {
        var order = orders.selectById(id);
        // Prepaid purchases and retries are reconciled against the original application, not per leg.
        if (order == null || "CLIENT_PURCHASE".equals(order.getSourceType()) || "ERROR_RETRY".equals(order.getOrderType()))
            return Map.of();
        var legs = report.items().stream().collect(Collectors.toMap(ChannelReport.Leg::deliveryNo, leg -> leg));
        var targets = db.query("SELECT delivery_no,fund_id FROM delivery_order WHERE order_id=? ORDER BY id",
                (rs,n) -> new Target(rs.getString(1), rs.getLong(2)), id);
        boolean redemption = "CLIENT_REDEMPTION".equals(order.getSourceType()) && "REDEEM".equals(order.getOrderType());
        boolean cumulative = redemption && !charges.configured(order.getProductId(), "SELL");
        var estimates = new LinkedHashMap<String, BigDecimal>();
        var rates = new HashMap<String, BigDecimal>();
        BigDecimal gross = BigDecimal.ZERO, charged = BigDecimal.ZERO;
        try {
            for (var target : targets) {
                var leg = legs.get(target.number());
                if (leg == null || "FAILED".equals(leg.result())) continue;
                var rate = rates.computeIfAbsent(leg.direction(), side -> cumulative && order.getClientFeeRate()!=null
                        ? order.getClientFeeRate() : TradeFeeRates.resolve(rules, order.getProductId(), side));
                BigDecimal fee;
                if (cumulative) {
                    // Follow settlement order (delivery id), not the order of the imported JSON.
                    gross = gross.add(leg.confirmedAmount());
                    var total = gross.multiply(rate).setScale(2, RoundingMode.HALF_UP);
                    fee = total.subtract(charged);
                    charged = total;
                } else if (!redemption && Set.of("BUY", "REDEEM").contains(order.getOrderType())) {
                    fee = FundCharges.charge(leg.confirmedAmount(), rate, "").fee();
                } else {
                    fee = charges.previewCharge(order, target.fund(), leg, report.actualConfirmDate(), rate);
                }
                estimates.put(target.number(), fee);
            }
        } catch (BusinessException unavailable) {
            // An incomplete lot history must not block receipt validation or produce a partial quotation.
            return Map.of();
        }
        return estimates;
    }
}
