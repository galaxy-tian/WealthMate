package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.SettlementConfirmItemRequest;
import com.example.advisor.trade.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/** New instructions bind to a trade date. Historical, undated instructions retain their original contract. */
@Service
@RequiredArgsConstructor
class ExecutionPricing {
    private final JdbcTemplate db;
    private final TradeCalendar calendar;
    void recordConfirmation(Long orderId, LocalDate actual, boolean filled, boolean replay, boolean channel) {
        calendar.recordConfirmation(orderId,actual,filled,replay,channel);
    }
    void requireUnclaimed(Long orderId) {calendar.requireUnclaimed(orderId);}
    TradeCalendar.Status schedule(Long orderId) {return calendar.status(orderId);}
    // The six frozen legacy acceptance packs replay historical, undated receipts.
    @org.springframework.beans.factory.annotation.Value("${trade.execution.bind-date:true}")
    private boolean enabled;

    void requireAuthorization(TradeOrder order) {
        if (!enabled) return;
        if (!"CLIENT_REDEMPTION".equals(order.getSourceType()) && db.queryForObject("""
                SELECT COUNT(*) FROM wealth_account a JOIN portfolio_product p ON p.id=a.product_id
                WHERE a.id=? AND p.id=? AND (p.status NOT IN ('LISTED','ACTIVE') OR EXISTS (
                    SELECT 1 FROM investment_agreement g WHERE g.customer_id=a.customer_id AND g.product_id=a.product_id
                    AND g.status IN ('REVOKED','TERMINATED') AND NOT EXISTS (
                      SELECT 1 FROM investment_agreement n WHERE n.customer_id=g.customer_id AND n.product_id=g.product_id
                      AND n.template_id=g.template_id AND n.status='SIGNED' AND n.signed_at>COALESCE(g.terminated_at,g.revoked_at,g.updated_at))))
                """,Integer.class,order.getWealthAccountId(),order.getProductId())>0)
            throw new BusinessException(409,"组合已停止新购或客户授权已终止，不能下发新指令，请核对在途委托");
    }
    void register(TradeOrder order) {
        if (!enabled) return;
        requireAuthorization(order);
        db.update("INSERT INTO trade_pricing_order(order_id,trade_date) VALUES(?,?)",
                order.getId(), calendar.register(order));
    }

    record Price(LocalDate day, BigDecimal nav) {
        void calculate(SettlementConfirmItemRequest row, TradeOrderItem item, boolean buy, int code) {
            if (nav == null || nav.signum() <= 0) throw new BusinessException(409, day + " 净值未公布，不能用其他日期的净值交割");
            if (row.getTradeDate() != null && !day.equals(row.getTradeDate())
                    || row.getExecutionNav() != null && nav.compareTo(row.getExecutionNav()) != 0)
                throw new BusinessException(409, "净值日期或价格已变化，请重新复核");
            boolean full = "SUCCESS".equals(row.getResult());
            // A target-value rebalance may have no requested shares, even for a sale.
            boolean byUnits = !buy && item.getShareAmount() != null && item.getShareAmount().signum() > 0;
            BigDecimal limit = byUnits ? item.getShareAmount() : item.getAmount();
            BigDecimal fixed = byUnits ? row.getConfirmedShare() : row.getConfirmedAmount();
            if (full && fixed == null) fixed = limit;
            if (limit == null || fixed == null || fixed.signum() <= 0 || fixed.scale() > 6
                    || (full ? fixed.compareTo(limit) != 0 : fixed.compareTo(limit) >= 0))
                throw new BusinessException(code, byUnits ? "请按原申请份额核对赎回数量" : "请按原申请金额核对成交本金");
            BigDecimal amount = byUnits ? fixed.multiply(nav).setScale(2, RoundingMode.HALF_UP) : fixed;
            BigDecimal units = byUnits ? fixed : fixed.divide(nav, 6, RoundingMode.HALF_UP);
            if (row.getConfirmedAmount() != null && amount.compareTo(row.getConfirmedAmount()) != 0
                    || row.getConfirmedShare() != null && units.compareTo(row.getConfirmedShare()) != 0)
                throw new BusinessException(code, "回报与交易日净值不符，请核对金额和份额");
            row.setConfirmedAmount(amount);
            row.setConfirmedShare(units);
        }
    }

    Map<Long,Price> resolve(TradeOrder order,List<TradeOrderItem> items,List<DeliveryOrder> deliveries,boolean replay) {
        var days = db.queryForList("SELECT trade_date FROM trade_pricing_order WHERE order_id=?",java.sql.Date.class,order.getId());
        if (days.isEmpty()) return Map.of();
        LocalDate day = days.get(0).toLocalDate();
        if (day.isAfter(LocalDate.now(TradeCalendar.ZONE))) throw new BusinessException(409,"未到交易日");
        Map<Long,Price> prices = new HashMap<>();
        if (replay) {
            for (var d: deliveries) {
                var saved = db.queryForList("SELECT confirmed_nav FROM trade_execution_price WHERE delivery_id=? AND nav_date=?",
                        BigDecimal.class,d.getId(),day);
                if (saved.isEmpty() && !"FAILED".equals(d.getResult())) throw new BusinessException(409,"缺少原始成交净值凭证");
                prices.put(d.getOrderItemId(),new Price(day,saved.isEmpty()?null:saved.get(0)));
            }
        } else for (var item: items) {
            var values = db.queryForList("SELECT nav FROM fund_nav WHERE fund_id=? AND nav_date=?",BigDecimal.class,item.getFundId(),day);
            if (values.size()>1) throw new BusinessException(409,"交易日净值存在冲突");
            prices.put(item.getId(), new Price(day,values.isEmpty()?null:values.get(0)));
        }
        return prices;
    }

    void store(List<DeliveryOrder> deliveries,Map<Long,Price> prices) {
        for (var d: deliveries) if (!"FAILED".equals(d.getResult())) {
            var price = prices.get(d.getOrderItemId());
            db.update("INSERT INTO trade_execution_price(delivery_id,nav_date,confirmed_nav) VALUES(?,?,?)",
                    d.getId(),price.day(),price.nav());
        }
    }
}
