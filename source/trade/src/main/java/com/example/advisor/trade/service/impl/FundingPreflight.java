package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.trade.entity.*;
import com.example.advisor.trade.mapper.*;
import com.example.advisor.trade.support.BusinessNoAllocator;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;

/** Preview is advisory. Every submit, including from the ordinary order screen, re-runs these checks under an account lock. */
@Service
@RequiredArgsConstructor
public class FundingPreflight {
    private final JdbcTemplate db;
    private final FundingCalendar clock;
    private final TradeCalendar calendar;
    private final TradeFunding funding;
    private final TradeOrderMapper orders;
    private final ErrorTradeRecordMapper errors;
    private final ExecutionPricing pricing;
    private final TradeOrderItemMapper items;
    private final WealthAccountMapper accounts;
    private final PortfolioProductRuleMapper rules;
    private final BusinessNoAllocator numbers;
    private final FundCharges charges;
    private final BatchAllocation allocation;
    private static final BigDecimal ZERO=BigDecimal.ZERO;
    public record Stage(long sellId,String sellNo,String sellStatus,long buyId,String buyNo,String buyStatus,
                        LocalDate sellDate, LocalDate earliest, BigDecimal remaining) {}
    public record Leg(String fundCode,String fundName,String direction,BigDecimal amount,BigDecimal units,BigDecimal fee,
                      BigDecimal sellable,boolean suspended,BigDecimal minimum,BigDecimal dailyLimit,BigDecimal used) {}
    public record Preview(LocalDate tradeDate, BigDecimal buy,BigDecimal buyFee,BigDecimal required, BigDecimal sale,
                          BigDecimal cash, BigDecimal transit, BigDecimal gap, boolean splittable, List<String> blocks,List<Leg> legs) {}
    private record Rule(String code,String name,boolean active,BigDecimal nav,boolean suspended,BigDecimal minimum,BigDecimal dailyLimit) {}
    private record Usage(BigDecimal sellable,BigDecimal used) {}

    Stage stage(long id) {
        if (!clock.enabled()) return null;
        var list=db.query("""
            SELECT s.id,s.order_no,s.status,b.id,b.order_no,b.status,p.trade_date,
              (SELECT COALESCE(SUM(r.net_amount-r.paid_amount),0) FROM trade_receivable r JOIN trade_order o ON o.id=r.order_id
                WHERE o.id=s.id OR (o.original_order_id=s.id AND o.order_type='ERROR_RETRY'))
            FROM trade_rebalance_stage g JOIN trade_order s ON s.id=g.sell_id JOIN trade_order b ON b.id=g.buy_id
            LEFT JOIN trade_pricing_order p ON p.order_id=s.id WHERE g.sell_id=? OR g.buy_id=?
            """,(rs,n)->new Stage(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getLong(4),rs.getString(5),rs.getString(6),
                rs.getObject(7,LocalDate.class),null,rs.getBigDecimal(8)),id,id);
        if (list.isEmpty()) return null;
        var g=list.get(0);
        return new Stage(g.sellId,g.sellNo,g.sellStatus,g.buyId,g.buyNo,g.buyStatus,g.sellDate,
                g.sellDate==null ? null : clock.after(g.sellDate,1),g.remaining);
    }
    boolean ownsBuy(TradeOrder order, Long sellId) {
        if (!clock.enabled() || sellId==null) return false;
        var g=stage(order.getId());
        return g!=null && g.buyId==order.getId() && g.sellId==sellId;
    }
    private Rule rule(TradeOrder order, TradeOrderItem i) {
        var rows=db.query("""
            SELECT f.fund_code,f.fund_name,f.status,f.latest_nav,COALESCE(l.suspended,0),COALESCE(l.minimum,0),l.daily_limit
            FROM fund f LEFT JOIN trade_funding_limit l ON l.fund_id=f.id AND l.product_id=? AND l.direction=? WHERE f.id=?
            """,(rs,n)->new Rule(rs.getString(1),rs.getString(2),rs.getInt(3)==1,rs.getBigDecimal(4),rs.getBoolean(5),rs.getBigDecimal(6),rs.getBigDecimal(7)),
            order.getProductId(),i.getDirection(),i.getFundId());
        if (rows.isEmpty()) throw new BusinessException(409,"未找到统一基金资料");
        return rows.get(0);
    }
    private Usage usage(TradeOrder o, TradeOrderItem i, LocalDate date) {
        var units=db.queryForObject("""
            SELECT COALESCE(SUM(share_amount),0) FROM account_position WHERE wealth_account_id=? AND fund_id=?
            """,BigDecimal.class,o.getWealthAccountId(),i.getFundId());
        return db.queryForObject("""
            SELECT COALESCE(SUM(CASE WHEN o.status IN ('SUBMITTED','PROCESSING','EXECUTING') AND i.direction='SELL'
                        THEN COALESCE(NULLIF(i.share_amount,0),?) ELSE 0 END),0),
                   COALESCE(SUM(CASE WHEN p.trade_date=? AND i.direction=? THEN
                        CASE WHEN o.status IN ('CONFIRMED','PARTIAL_CONFIRMED') THEN COALESCE(d.confirmed_amount,0) ELSE i.amount END ELSE 0 END),0)
            FROM trade_order o JOIN trade_order_item i ON i.order_id=o.id
            LEFT JOIN trade_pricing_order p ON p.order_id=o.id LEFT JOIN delivery_order d ON d.order_item_id=i.id
            WHERE o.wealth_account_id=? AND i.fund_id=? AND o.id<>? AND o.status IN ('SUBMITTED','PROCESSING','EXECUTING','CONFIRMED','PARTIAL_CONFIRMED')
            """,(rs,n)->new Usage(units.subtract(rs.getBigDecimal(1)).max(ZERO),rs.getBigDecimal(2)),
            units,date,i.getDirection(),o.getWealthAccountId(),i.getFundId(),o.getId());
    }
    private void checkStage(TradeOrder o, LocalDate today, List<String> blocks) {
        var g=stage(o.getId());
        if (g==null || g.buyId!=o.getId()) return;
        boolean resolved=orders.countUnresolvedItems(g.sellId)==0 && ("CONFIRMED".equals(g.sellStatus)
            || Set.of("PARTIAL_CONFIRMED","FAILED").contains(g.sellStatus) && TradeParentStatusAggregator.recovered(
                orders.selectById(g.sellId),errors.selectList(new LambdaQueryWrapper<ErrorTradeRecord>()
                    .eq(ErrorTradeRecord::getOrderId,g.sellId)),orders));
        if (!resolved) blocks.add("卖出尚未全部确认，请先完成交割或处理差错");
        if (g.remaining.signum()>0) blocks.add("卖出款尚未全部到账，剩余在途 "+g.remaining+" 元");
        if (g.earliest==null || today.isBefore(g.earliest)) blocks.add("须等到卖出交易日的下一开放日"+(g.earliest==null ? "（日历待补充）" : " "+g.earliest));
    }
    static BigDecimal gap(BigDecimal cost, BigDecimal cash) {return cost.subtract(cash).max(ZERO);}
    static boolean canSplit(boolean mixed, boolean valid, BigDecimal sale, BigDecimal gap) {
        return mixed && valid && sale.signum()>0 && sale.compareTo(gap)>=0;
    }
    private Preview assess(TradeOrder o, List<TradeOrderItem> rows, WealthAccount w, LocalDateTime at, boolean client) {
        if (w==null || !w.getProductId().equals(o.getProductId()) || Boolean.TRUE.equals(w.getIsTestData()))
            throw new BusinessException(409,"账户与交易产品不匹配");
        var blocks=new ArrayList<String>();
        if (!Set.of("ACTIVE","OPEN").contains(w.getStatus())) blocks.add("账户当前不可交易");
        boolean hasBuy=rows.stream().anyMatch(i->"BUY".equals(i.getDirection()));
        boolean hasSell=rows.stream().anyMatch(i->"SELL".equals(i.getDirection()));
        if (rows.isEmpty()) throw new BusinessException(409,"没有交易明细");
        var date=calendar.preview(o.getProductId(),hasBuy ? hasSell ? "MIXED":"BUY" : "SELL",at).tradeDate();
        if (!client) {
            checkStage(o,at.toLocalDate(),blocks);
            if ("REBALANCE".equals(o.getOrderType()) && "CREATED".equals(o.getStatus())) {
                try { allocation.check(o,w,rows,at.toLocalDate(),stage(o.getId())); }
                catch (BusinessException ex) { blocks.add(ex.getMessage()); }
            }
            if (!"ERROR_RETRY".equals(o.getOrderType()) && db.queryForObject("""
                SELECT COUNT(*) FROM rebalance_task WHERE id=? AND product_id=? AND approved_at IS NOT NULL AND approved_by IS NOT NULL
                  AND status IN ('ORDER_GENERATED','EXECUTING') AND (source_type='ACCOUNT_REBALANCE')=?
                """,Integer.class,o.getTaskId(),o.getProductId(),"ACCOUNT_REBALANCE".equals(o.getOrderType()))!=1)
                blocks.add("调仓任务未通过审批或已终止");
            if ("ACCOUNT_REBALANCE".equals(o.getOrderType()) && db.queryForObject("""
                SELECT COUNT(*) FROM account_rebalance a WHERE a.id=? AND a.account_id=? AND a.product_id=? AND a.confirmed_at IS NOT NULL
                  AND ((a.status='ORDER_GENERATED' AND a.trade_order_id=?) OR (a.status='EXECUTING' AND EXISTS (
                    SELECT 1 FROM trade_rebalance_stage g WHERE g.sell_id=a.trade_order_id AND g.buy_id=?)))
                """,Integer.class,o.getAccountRebalanceId(),w.getId(),o.getProductId(),o.getId(),o.getId())!=1)
                blocks.add("请核对单户方案的确认状态与关联账户");
        }
        var legs=new ArrayList<Leg>();
        BigDecimal buy=ZERO,buyFee=ZERO,sale=ZERO;
        var seen=new HashSet<String>();
        for (var i:rows) {
            boolean isBuy="BUY".equals(i.getDirection());
            var a=i.getAmount();
            if (a==null || a.signum()<=0 || (!isBuy && !"SELL".equals(i.getDirection()))) throw new BusinessException(409,"请核对明细方向与申请金额");
            Rule r=rule(o,i);
            Usage u=usage(o,i,date);
            if (!seen.add(i.getDirection()+":"+i.getFundId())) blocks.add(r.code+" 同方向存在重复明细，请核对");
            if (!r.active || r.suspended) blocks.add(r.code+" 暂停"+(isBuy?"申购":"赎回"));
            if (a.compareTo(r.minimum)<0) blocks.add(r.code+" 低于单笔最低金额 "+r.minimum+" 元");
            if (r.dailyLimit!=null && u.used.add(a).compareTo(r.dailyLimit)>0) blocks.add(r.code+" 超过本户当日限额 "+r.dailyLimit+" 元");
            var units=i.getShareAmount();
            if (!isBuy) {
                if ((units==null || units.signum()==0) && r.nav!=null && r.nav.signum()>0) units=a.divide(r.nav,6,RoundingMode.HALF_UP);
                if (units==null || units.signum()<=0 || units.compareTo(u.sellable)>0) blocks.add(r.code+" 卖出份额不足或无法估算，可卖 "+u.sellable+" 份");
            }
            var fee=charges.estimate(o.getProductId(),w.getId(),i.getFundId(),i.getDirection(),a,units,TradeFeeRates.resolve(rules,o.getProductId(),i.getDirection()));
            if (isBuy) { buy=buy.add(a);buyFee=buyFee.add(fee); } else sale=sale.add(a.subtract(fee));
            legs.add(new Leg(r.code,r.name,i.getDirection(),a,units,fee,isBuy?null:u.sellable,r.suspended,r.minimum,r.dailyLimit,u.used));
        }
        var required=buy.add(buyFee).setScale(2,RoundingMode.CEILING);
        var gap=gap(required,w.getAvailableCash());
        boolean split=canSplit(hasBuy && hasSell && !client && !"ERROR_RETRY".equals(o.getOrderType()),blocks.isEmpty(),sale,gap);
        if (!client && gap.signum()>0) blocks.add("可用资金不足，尚缺 "+gap.setScale(2,RoundingMode.CEILING).toPlainString()+" 元。预计卖出款和在途款均不可用");
        return new Preview(date,buy,buyFee,required,sale,w.getAvailableCash(),funding.inTransit(w.getId()),gap,split,blocks,legs);
    }
    List<TradeOrderItem> rows(long orderId) {
        return items.selectList(new LambdaQueryWrapper<TradeOrderItem>().eq(TradeOrderItem::getOrderId,orderId).orderByAsc(TradeOrderItem::getId));
    }
    Preview preview(TradeOrder o) {
        pricing.requireAuthorization(o);
        return assess(o,rows(o.getId()),accounts.selectById(o.getWealthAccountId()),calendar.instructionTime(),false);
    }
    void verify(TradeOrder order,List<TradeOrderItem> lines,boolean client) {
        if (!clock.enabled()) return;
        var account=accounts.lockById(order.getWealthAccountId());
        var at=client?order.getSubmittedAt():calendar.instructionTime();
        if (!client) order.setSubmittedAt(at);
        var view=assess(order,lines,account,at,client);
        if (!view.blocks.isEmpty()) throw new BusinessException(409,String.join("；",view.blocks));
        boolean clientRetry="ERROR_RETRY".equals(order.getOrderType()) && order.getOriginalOrderId()!=null &&
            "CLIENT_PURCHASE".equals(orders.selectById(order.getOriginalOrderId()).getSourceType());
        if (!client && !clientRetry) funding.reserve(order,account,view.required);
        funding.bind(order);
    }
    // Called from the same transaction that submits the sell leg. Preserve item ids and the original approval.
    long split(TradeOrder o) {
        var actor=WorkspaceAccess.requireOperator();
        if (!Set.of("ACCOUNT_REBALANCE","REBALANCE").contains(o.getOrderType()) || !"CREATED".equals(o.getStatus()))
            throw new BusinessException(409,"只允许对待下单的混合调仓分日执行");
        var lines=rows(o.getId());
        var check=assess(o,lines,accounts.lockById(o.getWealthAccountId()),calendar.instructionTime(),false);
        if (!check.splittable || lines.stream().anyMatch(i->!"CREATED".equals(i.getStatus()))) throw new BusinessException(409,"不满足分日条件，请重新预检");
        var child=new TradeOrder();
        child.setOrderNo(numbers.nextTradeOrderNo()); child.setBusinessKey("STAGE:BUY:"+o.getId());
        child.setProductId(o.getProductId()); child.setWealthAccountId(o.getWealthAccountId()); child.setTaskId(o.getTaskId());
        child.setOrderType(o.getOrderType()); child.setSourceType(o.getSourceType()); child.setAccountRebalanceId(o.getAccountRebalanceId());
        child.setStatus("CREATED"); orders.insert(child);
        for (var i:lines) if ("BUY".equals(i.getDirection())) {
            i.setOrderId(child.getId());
            if (items.updateById(i)!=1) throw new BusinessException(409,"调仓买入明细已发生变化");
        }
        db.update("INSERT INTO trade_rebalance_stage(sell_id,buy_id,operator_id) VALUES(?,?,?)",o.getId(),child.getId(),actor.id());
        return child.getId();
    }
}
