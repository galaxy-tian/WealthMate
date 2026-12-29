package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class FundingDesk {
    private final TradeFunding funding;
    private final TradeCalendar calendar;
    private final FundingPreflight preflight;
    private final TradeOrderMapper orders;
    private final JdbcTemplate db;
    public record Page(List<Map<String,Object>> records, long total, FundingCalendar.Clock clock) {}
    private static final String ORDERS="""
        SELECT o.id AS orderId,o.order_no AS orderNo,o.status AS orderStatus,o.order_type AS orderType,
          w.id AS accountId,w.account_no AS accountNo,p.product_name AS productName,w.available_cash AS availableCash,
          w.total_asset AS totalAsset,w.frozen_amount AS frozen,t.task_no AS taskNo,t.status AS taskStatus,
          x.trade_date AS tradeDate,r.due_on AS dueOn,r.net AS net,r.paid AS paid,r.remaining AS remaining,
          CASE WHEN g.sell_id=o.id THEN 'SELL' WHEN g.buy_id=o.id THEN 'BUY' ELSE '' END AS stage,
          CASE WHEN r.remaining=0 THEN 'PAID' WHEN r.remaining>0 AND r.due_on<? THEN 'OVERDUE'
            WHEN r.paid>0 THEN 'PART' WHEN r.remaining>0 THEN 'TRANSIT'
            WHEN o.status='CREATED' THEN 'READY' WHEN o.status='SUBMITTED' THEN 'SENT' ELSE 'CLOSED' END AS state
        FROM trade_order o JOIN wealth_account w ON w.id=o.wealth_account_id JOIN portfolio_product p ON p.id=w.product_id
        LEFT JOIN rebalance_task t ON t.id=o.task_id LEFT JOIN trade_pricing_order x ON x.order_id=o.id
        LEFT JOIN trade_rebalance_stage g ON g.sell_id=o.id OR g.buy_id=o.id
        LEFT JOIN (SELECT order_id,MIN(CASE WHEN paid_amount<net_amount THEN due_on END) AS due_on,
          SUM(net_amount) net,SUM(paid_amount) paid,SUM(net_amount-paid_amount) remaining FROM trade_receivable GROUP BY order_id) r ON r.order_id=o.id
        WHERE w.is_test_data=0 AND (o.order_type IN ('REBALANCE','ACCOUNT_REBALANCE','ERROR_RETRY','REDEEM') OR r.order_id IS NOT NULL)
        """;
    // Full outer union includes out-of-basket positions and target funds with zero actual holding.
    private static final String DRIFT="""
        WITH positions AS (SELECT wealth_account_id AS aid,fund_id,SUM(market_value) mv FROM account_position GROUP BY wealth_account_id,fund_id),
        weights AS (SELECT product_id,fund_id,SUM(target_weight) target FROM portfolio_holding GROUP BY product_id,fund_id),
        scope AS (SELECT aid,fund_id FROM positions UNION SELECT w.id,h.fund_id FROM wealth_account w JOIN weights h ON h.product_id=w.product_id),
        differences AS (
          SELECT w.id AS accountId,w.account_no AS accountNo,w.total_asset AS totalAsset,w.available_cash AS availableCash,
            p.product_name AS productName,f.fund_code AS fundCode,f.fund_name AS fundName,
            COALESCE(h.target,0)*100 AS target,COALESCE(a.mv,0) AS marketValue,
            COALESCE(a.mv,0)*100/NULLIF(w.total_asset,0) AS actual,COALESCE(v.drift_limit,3) AS threshold,
            (COALESCE(a.mv,0)/NULLIF(w.total_asset,0)-COALESCE(h.target,0))*100 AS deviation
          FROM scope s JOIN wealth_account w ON w.id=s.aid JOIN portfolio_product p ON w.product_id=p.id JOIN fund f ON f.id=s.fund_id
          LEFT JOIN positions a ON a.aid=s.aid AND a.fund_id=s.fund_id LEFT JOIN weights h ON h.product_id=p.id AND h.fund_id=s.fund_id
          LEFT JOIN trade_funding_rule v ON v.product_id=p.id
          WHERE w.status IN ('ACTIVE','OPEN') AND w.is_test_data=0 AND w.total_asset>0
            AND EXISTS (SELECT 1 FROM weights h2 WHERE h2.product_id=w.product_id))
        """;
    public Page search(String keyword, String state, int page, boolean monitor) {
        if (page<1 || page>100000 || keyword.length()>100) throw new BusinessException(400,"请核对查询条件");
        var date=calendar.fundingClock();
        var params=new ArrayList<Object>();
        String base;
        if (monitor) {
            base=DRIFT+"""
                SELECT * FROM (SELECT d.*, ROW_NUMBER() OVER(PARTITION BY accountId ORDER BY ABS(deviation) DESC,fundCode) AS priorityNo,
                IF(ABS(deviation)>=threshold,'ALERT','NORMAL') AS state FROM differences d) q WHERE priorityNo=1
                AND (LOCATE(?,accountNo)>0 OR LOCATE(?,productName)>0 OR EXISTS (SELECT 1 FROM differences m WHERE m.accountId=q.accountId
                  AND (LOCATE(?,m.fundCode)>0 OR LOCATE(?,m.fundName)>0)))
                """;
        } else {
            base="SELECT * FROM ("+ORDERS+"""
                ) q WHERE (LOCATE(?,orderNo)>0 OR LOCATE(?,accountNo)>0 OR LOCATE(?,productName)>0 OR LOCATE(?,taskNo)>0
                OR EXISTS(SELECT 1 FROM delivery_order d LEFT JOIN trade_cash_receipt c ON c.delivery_id=d.id WHERE d.order_id=q.orderId
                   AND (LOCATE(?,d.delivery_no)>0 OR LOCATE(?,UPPER(c.voucher))>0)))
                """;
            params.add(date.date());
        }
        params.addAll(Collections.nCopies(monitor?4:6,keyword.strip().toUpperCase(Locale.ROOT)));
        if (!state.isBlank()) {base+=" AND state=?";params.add(state);}
        long count=db.queryForObject("SELECT COUNT(*) FROM ("+base+") matched",Long.class,params.toArray());
        String sort=monitor?" ORDER BY ABS(deviation) DESC,accountId DESC":" ORDER BY orderId DESC";
        params.add((page-1)*10);
        return new Page(db.queryForList(base+sort+" LIMIT 10 OFFSET ?",params.toArray()),count,date);
    }
    public List<Map<String,Object>> drift(long accountId) {
        return db.queryForList(DRIFT+"SELECT * FROM differences WHERE accountId=? ORDER BY ABS(deviation) DESC,fundCode",accountId);
    }
    public Map<String,Object> detail(long orderId) {
        var date=calendar.fundingClock();
        var list=db.queryForList(ORDERS+" AND o.id=?",date.date(),orderId);
        if (list.size()!=1) throw new BusinessException(404,"交易单不存在或不属于该工作台");
        var m=list.get(0);
        var o=orders.selectById(orderId);
        m.put("clock",date);m.put("group",preflight.stage(orderId));m.put("funding",funding.summary(orderId));
        m.put("drift",drift(o.getWealthAccountId()));
        if ("CREATED".equals(o.getStatus()) && !"REDEEM".equals(o.getOrderType())) {
            try { m.put("check",preflight.preview(o)); }
            catch (BusinessException ex) { m.put("blocked",ex.getMessage()); }
        }
        m.put("legs",db.queryForList("""
            SELECT f.fund_code AS fundCode,i.direction,i.amount,i.share_amount AS units,d.delivery_no AS deliveryNo,
              d.result,d.confirmed_amount AS gross,d.confirmed_share AS confirmed,d.error_reason AS reason,
              (SELECT SUM(fee_amount) FROM fee_detail WHERE delivery_order_id=d.id AND status='DEBITED') AS fee
            FROM trade_order_item i JOIN fund f ON f.id=i.fund_id LEFT JOIN delivery_order d ON d.order_item_id=i.id
            WHERE i.order_id=? ORDER BY i.id
            """,orderId));
        m.put("history",db.queryForList("""
            SELECT c.voucher,u.display_name AS operatorName,DATE_FORMAT(c.registered_at,'%Y-%m-%d %H:%i:%s') AS createdAt
            FROM trade_cash_receipt c JOIN trade_receivable r ON c.delivery_id=r.delivery_id JOIN ua_user u ON u.id=c.operator_id
            WHERE r.order_id=? ORDER BY c.registered_at
            """,orderId));
        return m;
    }
}
