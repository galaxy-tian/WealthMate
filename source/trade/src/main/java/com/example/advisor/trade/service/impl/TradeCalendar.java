package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.TradeOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.*;
import java.util.*;

/** Calendar dates are Shanghai civil dates. Missing dates never mean open. */
@Service
@RequiredArgsConstructor
public class TradeCalendar {
    private final JdbcTemplate db;
    private final FundingCalendar clock;
    @Value("${trade.channel.enabled:false}") private boolean enabled;
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static LocalDateTime now() { return LocalDateTime.now(ZONE).withNano(0); }
    @Value("${advisor.unified:false}") private boolean unified;

    static LocalDateTime startupTime() {
        String date=System.getProperty("wealthmate.trade.date","system");
        return "system".equals(date) ? now() : LocalDate.parse(date).atTime(10,0);
    }
    @jakarta.annotation.PostConstruct
    void initializeDay() {
        if (unified) db.update("INSERT IGNORE INTO wm_business_day(id,business_day) VALUES(1,?)",startupTime().toLocalDate());
    }

    // A restart or a new NAV upload alone must never change the classroom instruction date.
    public LocalDateTime instructionTime() {
        if (clock.replay()) return clock.now();
        if (!unified || "system".equals(System.getProperty("wealthmate.trade.date","system"))) return startupTime();
        return db.queryForObject("SELECT business_day FROM wm_business_day WHERE id=1",LocalDate.class).atTime(10,0);
    }

    FundingCalendar.Clock fundingClock() {
        return clock.replay() ? clock.clock() : new FundingCalendar.Clock(instructionTime().toLocalDate(),false,null);
    }

    void advanceAfterClose(LocalDate day, long runId) {
        db.update("UPDATE wm_business_day SET business_day=?,close_run_id=? WHERE id=1 AND business_day<?",day,runId,day);
    }

    // One account posting uses one date across fees, cash, income and the balance snapshot.
    // Spring removes the binding on both commit and rollback, including channel-worker transactions.
    private record Posting(long account, LocalDateTime time) implements TransactionSynchronization {}
    LocalDateTime postingTime(long account) { return postingTime(account,null); }
    LocalDateTime postingTime(long account, LocalDate actual) {
        boolean inTx = TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive();
        if (inTx) for (var item:TransactionSynchronizationManager.getSynchronizations()) {
            if (item instanceof Posting prior && prior.account()==account) {
                if(actual!=null && !actual.equals(prior.time().toLocalDate()))
                    throw new BusinessException(409,"同一笔入账的日期不一致");
                return prior.time();
            }
        }
        var at=instructionTime();
        // The caller holds the account lock. A locking read also sees the last committed snapshot
        // if another transaction closed the account while this request was waiting for that lock.
        var latest=db.queryForList("SELECT asset_date FROM wealth_account_asset WHERE account_id=? ORDER BY asset_date DESC LIMIT 1 FOR UPDATE",
                LocalDate.class,account);
        if (actual!=null) at=actual.atTime(at.toLocalTime());
        if (!latest.isEmpty() && at.toLocalDate().isBefore(latest.get(0))) {
            if (actual!=null) throw new BusinessException(409,
                    "实际入账日 "+actual+" 早于账户最近快照 "+latest.get(0)+"，请复核回报，不能覆盖历史");
            at=latest.get(0).atTime(at.toLocalTime());
        }
        if (inTx) TransactionSynchronizationManager.registerSynchronization(new Posting(account,at));
        return at;
    }

    public boolean enabled() { return enabled; }
    record Day(LocalDate date, boolean open, String note) {}
    public record Plan(LocalDate tradeDate, LocalDate confirmDate, int confirmDays, LocalTime cutoff, String reason) {}
    public record Status(LocalDate tradeDate, LocalDate confirmDate, int confirmDays, LocalTime cutoff,
                         String reason, String state, LocalDate actualConfirmDate) {}
    record Rule(LocalTime cutoff, int days) {}

    static Plan plan(LocalDateTime time, LocalTime cutoff, int days, List<Day> calendar) {
        if (days < 0 || days > 60) throw new BusinessException(409,"确认周期超出可用范围，请核对产品规则");
        LocalDate date = time.toLocalDate(), trade = null;
        String reason = null;
        int remaining = days;
        for (Day day : calendar) {
            if (!date.equals(day.date())) break;
            boolean first = date.equals(time.toLocalDate());
            if (first) reason = !day.open() ? day.note()+"休市，顺延至下一交易日" :
                    !time.toLocalTime().isBefore(cutoff) ? "已到受理截点，顺延至下一交易日" : "截点前受理，按当日计价";
            if (day.open() && (!first || time.toLocalTime().isBefore(cutoff))) {
                if (trade == null) trade = date;
                else remaining--;
                if (remaining == 0) return new Plan(trade, date, days, cutoff, reason);
            }
            date = date.plusDays(1);
        }
        if (trade == null) throw new BusinessException(409,"交易日历未覆盖 "+date+"，请补充日历后再提交");
        return new Plan(trade, null, days, cutoff, reason+"，预计确认日待补充日历");
    }
    private Rule rule(long product, String direction) {
        var rows = db.query("""
            SELECT COALESCE(w.cutoff,'15:00:00'),
                IF(?='BUY',COALESCE(r.buy_confirm_days,1),COALESCE(r.redeem_confirm_days,3))
            FROM portfolio_product p LEFT JOIN portfolio_product_rule r ON r.product_id=p.id AND r.status='ACTIVE'
            LEFT JOIN trade_product_window w ON w.product_id=p.id AND w.direction=? WHERE p.id=?
            """, (rs,n)->new Rule(LocalTime.parse(rs.getString(1)),rs.getInt(2)), direction,direction,product);
        if (rows.size()!=1) throw new BusinessException(409,"无法确定唯一产品确认规则");
        return rows.get(0);
    }
    public Plan preview(long product, String direction, LocalDateTime at) {
        if (at==null || !List.of("BUY","SELL","MIXED").contains(Objects.toString(direction,"")))
            throw new BusinessException(400,"请填写受理时间和交易方向");
        Rule terms;
        if ("MIXED".equals(direction)) {
            Rule buy=rule(product,"BUY"),sell=rule(product,"SELL");
            terms=new Rule(buy.cutoff().isBefore(sell.cutoff()) ? buy.cutoff() : sell.cutoff(),Math.max(buy.days(),sell.days()));
        } else terms=rule(product,direction);
        var calendar=db.query("""
            SELECT market_day,is_open,note FROM trade_market_day WHERE market_day>=? ORDER BY market_day LIMIT 128
            """, (rs,n)->new Day(rs.getDate(1).toLocalDate(),rs.getBoolean(2),rs.getString(3)),at.toLocalDate());
        return plan(at,terms.cutoff(),terms.days(),calendar);
    }
    LocalDate register(TradeOrder order) {
        if (!enabled) return order.getSubmittedAt().toLocalDate();
        var sides=db.queryForList("SELECT DISTINCT direction FROM trade_order_item WHERE order_id=?",String.class,order.getId());
        if (sides.isEmpty()) throw new BusinessException(409,"没有可下发的交易明细");
        boolean buy=sides.stream().anyMatch(x->Set.of("BUY","SUBSCRIBE").contains(x));
        boolean sell=sides.stream().anyMatch(x->Set.of("SELL","REDEEM").contains(x));
        if(!buy && !sell) throw new BusinessException(409,"无法判断交易方向");
        Plan p=preview(order.getProductId(),buy && sell ? "MIXED" : buy ? "BUY" : "SELL",order.getSubmittedAt());
        db.update("INSERT INTO trade_channel_instruction(order_id,cutoff,confirm_days,confirm_date,reason) VALUES(?,?,?,?,?)",
                order.getId(),p.cutoff(),p.confirmDays(),p.confirmDate(),p.reason());
        return p.tradeDate();
    }
    public Status status(Long orderId) {
        if (!enabled) return null;
        var rows=db.query("""
            SELECT p.trade_date,c.confirm_date,c.confirm_days,c.cutoff,c.reason,
              COALESCE(r.state,CASE o.status WHEN 'CANCELLED' THEN 'CANCELLED' WHEN 'SUBMITTED' THEN 'PENDING' ELSE 'MANUAL' END),x.actual_confirm_date
            FROM trade_channel_instruction c JOIN trade_pricing_order p ON p.order_id=c.order_id
            JOIN trade_order o ON o.id=c.order_id LEFT JOIN trade_channel_receipt r ON r.order_id=c.order_id
            LEFT JOIN trade_channel_confirmation x ON x.order_id=c.order_id
            WHERE c.order_id=?
            """, (rs,n)->new Status(rs.getObject(1,LocalDate.class),rs.getObject(2,LocalDate.class),rs.getInt(3),
                         rs.getTime(4).toLocalTime(),rs.getString(5),rs.getString(6),rs.getObject(7,LocalDate.class)),orderId);
        return rows.isEmpty()?null:rows.get(0);
    }
    void recordConfirmation(Long orderId, LocalDate actual, boolean filled, boolean replay, boolean channel) {
        Status instruction=status(orderId);
        if(instruction==null) {
            if(channel || actual!=null) throw new BusinessException(409,"未找到原渠道指令");
            return;
        }
        if(replay) {
            if(!Objects.equals(actual,instruction.actualConfirmDate())) throw new BusinessException(409,"份额确认日与原回报不一致");
            return;
        }
        if(!filled) {
            if(actual!=null) throw new BusinessException(400,"整单失败请勿填写份额确认日");
            return;
        }
        if(actual==null || actual.isBefore(instruction.tradeDate()) || actual.isAfter(clock.now().toLocalDate()))
            throw new BusinessException(409,"请核对实际份额确认日，日期不得早于交易日或晚于今天");
        if(db.queryForObject("SELECT COUNT(*) FROM trade_market_day WHERE market_day=? AND is_open=1",Integer.class,actual)!=1)
            throw new BusinessException(409,"份额确认日不在已配置的开放日内，请核对日历和回报");
        db.update("INSERT INTO trade_channel_confirmation(order_id,actual_confirm_date,source_type) VALUES(?,?,?)",
                orderId,actual,channel ? "RECEIPT" : "MANUAL");
    }
    // Call only while the order row is locked. The same lock serializes acceptance and cancellation.
    void requireUnclaimed(Long orderId) {
        if (enabled && db.queryForObject("SELECT COUNT(*) FROM trade_channel_receipt WHERE order_id=? AND state<>'POSTED'",Integer.class,orderId)>0)
            throw new BusinessException(409,"该单已有渠道回报，请在交易通道中核对，不能重复交割或撤单");
    }
}
