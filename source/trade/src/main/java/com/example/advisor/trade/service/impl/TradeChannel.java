package com.example.advisor.trade.service.impl;

import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.service.TradeSettlementService;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.TransactionDefinition;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TradeChannel {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final TradeSettlementService settlement;
    private final PlatformTransactionManager manager;
    private final ChannelAccounting accounting;
    private final TradeFunding funding;
    private final FundingCalendar clock;
    // Keep the wire format of the signed-off report separate from display-only estimates.
    public record Preview(@JsonUnwrapped ChannelReport report, Map<String, BigDecimal> estimatedFees) {}
    public record Ack(String receiptNo,String state,boolean duplicate) {}
    private record Saved(String number,String payload,String state) {}
    private static final String ROWS="""
        SELECT o.id AS orderId,o.order_no AS orderNo,w.account_no AS accountNo,o.status AS orderStatus,
         w.available_cash AS availableCash,w.total_asset AS totalAsset,
         COALESCE((SELECT SUM(f.fee_amount) FROM fee_detail f
           WHERE f.trade_order_id=o.id AND f.account_id=w.id AND f.status IN ('DEBITED','REFUNDED')),
           CASE WHEN o.status IN ('CONFIRMED','PARTIAL_CONFIRMED','FAILED') THEN 0 END) AS actualFee,
         o.product_id AS productId,b.product_name AS productName,DATE_FORMAT(o.submitted_at,'%Y-%m-%d %H:%i:%s') AS submittedAt,
         p.trade_date AS tradeDate,c.confirm_date AS confirmDate,x.actual_confirm_date AS actualConfirmDate,c.confirm_days AS confirmDays,
         TIME_FORMAT(c.cutoff,'%H:%i:%s') AS cutoff,c.reason,r.receipt_no AS receiptNo,r.message,
         DATE_FORMAT(r.received_at,'%Y-%m-%d %H:%i:%s') AS receivedAt,DATE_FORMAT(r.posted_at,'%Y-%m-%d %H:%i:%s') AS postedAt,
         COALESCE(r.attempts,0) AS attempts,
         COALESCE(r.state,CASE o.status WHEN 'CANCELLED' THEN 'CANCELLED' WHEN 'SUBMITTED' THEN 'PENDING' ELSE 'MANUAL' END) AS state
         FROM trade_channel_instruction c JOIN trade_order o ON o.id=c.order_id
         JOIN trade_pricing_order p ON p.order_id=c.order_id JOIN wealth_account w ON w.id=o.wealth_account_id
         JOIN portfolio_product b ON b.id=o.product_id LEFT JOIN trade_channel_receipt r ON r.order_id=c.order_id
         LEFT JOIN trade_channel_confirmation x ON x.order_id=o.id
         WHERE w.is_test_data=0
        """;
    public record Page(List<Map<String,Object>> records,long total) {}
    public Page search(String keyword,String state,int page) {
        if(page<1 || page>100000 || keyword.length()>100) throw new BusinessException(400,"请核对查询条件");
        String where="""
           WHERE (?='' OR state=?) AND (LOCATE(?,orderNo)>0 OR LOCATE(?,accountNo)>0 OR LOCATE(?,productName)>0 OR LOCATE(?,receiptNo)>0)
           """;
        String key=keyword.trim();
        Long count=db.queryForObject("SELECT COUNT(*) FROM ("+ROWS+") t "+where,Long.class,state,state,key,key,key,key);
        var rows=db.queryForList("SELECT * FROM ("+ROWS+") t "+where+" ORDER BY orderId DESC LIMIT 15 OFFSET ?",state,state,key,key,key,key,(page-1)*15);
        return new Page(rows,count);
    }
    private Map<String,Object> find(long id) {
        var rows=db.queryForList(ROWS+" AND o.id=?",id);
        if(rows.size()!=1) throw new BusinessException(404,"未找到该渠道指令");
        return rows.get(0);
    }
    private List<ChannelReport.Target> targets(long id) {
        return db.query("""
            SELECT d.id,d.delivery_no,f.fund_code,d.direction,i.amount,i.share_amount FROM delivery_order d
            JOIN trade_order_item i ON i.id=d.order_item_id AND i.order_id=d.order_id AND i.fund_id=d.fund_id AND i.direction=d.direction
            JOIN fund f ON f.id=d.fund_id WHERE d.order_id=? ORDER BY d.id
            """,(rs,n)->new ChannelReport.Target(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),
                            rs.getBigDecimal(5),rs.getBigDecimal(6)),id);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> detail(long id) {
        var row=find(id);row.put("items",targets(id));
        row.put("events",db.queryForList("""
            SELECT e.receipt_no AS receiptNo,e.event_type AS eventType,e.detail,
              COALESCE(u.display_name,'系统') AS actor,DATE_FORMAT(e.event_time,'%Y-%m-%d %H:%i:%s') AS eventTime
              FROM trade_channel_event e LEFT JOIN ua_user u ON u.id=e.actor_id WHERE e.order_id=? ORDER BY e.id DESC LIMIT 100
            """,id));
        var reports=db.queryForList("SELECT payload FROM trade_channel_original WHERE order_id=? ORDER BY id DESC",String.class,id)
                .stream().map(this::decode).toList();
        row.put("reports",reports);
        row.put("funding",funding.summary(id));
        if (Set.of("POSTED", "MANUAL").contains(row.get("state")) && row.get("actualFee") instanceof BigDecimal fee)
            row.put("settlement", accounting.settlement(id, fee));
        if ("WAIT_NAV".equals(row.get("state"))) {
            reports.stream().filter(report -> report.receiptNo().equals(row.get("receiptNo"))).findFirst()
                    .ifPresent(report -> row.put("navGaps", accounting.navGaps(id, report)));
        }
        return row;
    }
    private String encode(ChannelReport report) {
        try {return json.writeValueAsString(report);} catch(JsonProcessingException e) {throw ChannelReport.invalid("回报格式不正确");}
    }
    private ChannelReport decode(String text) {
        try {return json.readValue(text,ChannelReport.class);} catch(JsonProcessingException e) {throw ChannelReport.invalid("回报原文无法读取");}
    }
    private void log(long orderId,String no,String type,String detail,Long actor) {
        db.update("INSERT INTO trade_channel_event(order_id,receipt_no,event_type,detail,actor_id) VALUES(?,?,?,?,?)",
                orderId,no,type,detail,actor);
    }
    private List<Saved> saved(long id,boolean lock) {
        return db.query("SELECT receipt_no,payload,state FROM trade_channel_receipt WHERE order_id=?"+(lock?" FOR UPDATE":""),
                (rs,n)->new Saved(rs.getString(1),rs.getString(2),rs.getString(3)),id);
    }
    private com.example.advisor.trade.dto.SettlementConfirmRequest validate(long id,ChannelReport report) {
        var order=find(id);
        if(!report.orderNo().equals(order.get("orderNo")) || !report.accountNo().equals(order.get("accountNo"))
                || !report.tradeDate().toString().equals(String.valueOf(order.get("tradeDate"))))
            throw new BusinessException(409,"交易单号、账户或交易日与渠道指令不一致");
        return report.bind(id,targets(id));
    }
    @Transactional(readOnly=true)
    public Preview preview(long id,ChannelReport raw) {
        var report=raw.normalized();
        validate(id,report);
        return new Preview(report, accounting.estimate(id, report));
    }
    @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
    public Ack receive(long id,ChannelReport raw,String replaces) {
        var actor=WorkspaceAccess.requireOperator();
        var report=raw.normalized();
        var status=db.queryForList("SELECT status FROM trade_order WHERE id=? FOR UPDATE",String.class,id);
        validate(id,report);
        String no=report.receiptNo(),payload=encode(report);
        var current=saved(id,false);
        if(!current.isEmpty()) {
            var old=current.get(0);
            if(old.number().equals(no) && old.payload().equals(payload)) {
                log(id,no,"DUPLICATE","相同回报已接收，未重复入账",actor.id());
                return new Ack(no,old.state(),true);
            }
            if(!"REVIEW".equals(old.state()) || !old.number().equals(replaces) || no.equals(old.number()))
                throw new BusinessException(409,"回报与原记录冲突，原回报已保留");
        } else if(replaces!=null) throw new BusinessException(409,"缺少被更正的原回报");
        if(!status.equals(List.of("SUBMITTED"))) throw new BusinessException(409,"交易单已结束，不能再接收回报");
        try {
            db.update("INSERT INTO trade_channel_original(order_id,receipt_no,payload,operator_id) VALUES(?,?,?,?)",id,no,payload,actor.id());
            if(current.isEmpty()) {
                db.update("INSERT INTO trade_channel_receipt(order_id,receipt_no,payload,operator_id) VALUES(?,?,?,?)",id,no,payload,actor.id());
                log(id,no,"RECEIVED","已接收，等待自动核对",actor.id());
            } else {
                if(db.update("""
                    UPDATE trade_channel_receipt SET receipt_no=?,payload=?,operator_id=?,state='RECEIVED',attempts=0,
                      message=NULL,next_attempt=NOW(3),received_at=NOW(3) WHERE order_id=? AND receipt_no=? AND state='REVIEW'
                    """,no,payload,actor.id(),id,replaces)!=1) throw new BusinessException(409,"回报已变化，请刷新");
                log(id,no,"CORRECTED","更正回报 "+replaces+"，原文已保留",actor.id());
            }
        } catch(DuplicateKeyException e) {throw new BusinessException(409,"回报编号已使用，请核对原回报");}
        return new Ack(no,"RECEIVED",false);
    }
    @Transactional
    public void retry(long id,String number) {
        var actor=WorkspaceAccess.requireOperator();
        if(db.update("""
            UPDATE trade_channel_receipt SET state='RECEIVED',next_attempt=NOW(3),message=NULL
            WHERE order_id=? AND receipt_no=? AND state IN ('WAIT_NAV','WAIT_DATE','REVIEW')
            """,id,number)!=1) throw new BusinessException(409,"回报状态已变化，请刷新后核对");
        log(id,number,"RETRY","重新核对原回报",actor.id());
    }
    public List<Long> due() {
        return db.queryForList("""
            SELECT order_id FROM trade_channel_receipt WHERE state IN ('RECEIVED','WAIT_NAV','WAIT_DATE')
             AND next_attempt<=NOW(3) ORDER BY next_attempt,order_id LIMIT 30
            """,Long.class);
    }
    /** Receipt and ledger commit together. Failure recording runs only after rollback. */
    public void process(long id) {
        TransactionTemplate tx=new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        String[] attempted=new String[1];
        try {
            tx.executeWithoutResult(status->{
                var rows=saved(id,true);
                if(rows.isEmpty()) return;
                var r=rows.get(0);
                if(!List.of("RECEIVED","WAIT_NAV","WAIT_DATE").contains(r.state()) || db.queryForObject(
                        "SELECT COUNT(*) FROM trade_channel_receipt WHERE order_id=? AND next_attempt<=NOW(3)",Integer.class,id)==0) return;
                attempted[0]=r.number();
                var report=decode(r.payload());
                var request=validate(id,report);
                var today=clock.now().toLocalDate();
                if(report.tradeDate().isAfter(today) || (report.actualConfirmDate()!=null && report.actualConfirmDate().isAfter(today))) {
                    waitFor(id,r,"WAIT_DATE","尚未到交易日或份额确认日，保留回报");return;
                }
                for(var leg:report.items()) if(!"FAILED".equals(leg.result())) {
                    var navs=db.queryForList("""
                        SELECT n.nav FROM delivery_order d JOIN fund_nav n ON n.fund_id=d.fund_id AND n.nav_date=?
                        WHERE d.order_id=? AND d.delivery_no=?
                        """,java.math.BigDecimal.class,report.tradeDate(),id,leg.deliveryNo());
                    if(navs.isEmpty()){waitFor(id,r,"WAIT_NAV",report.tradeDate()+" 基金 "+leg.fundCode()+" 净值未公布");return;}
                    if(navs.size()!=1 || navs.get(0).compareTo(leg.nav())!=0)
                        throw new BusinessException(409,"回报净值与交易日净值不符，请核实并取得更正回报");
                }
                settlement.confirmChannelSettlement(request);
                db.update("""
                    UPDATE trade_channel_receipt SET state='POSTED',attempts=attempts+1,next_attempt=NULL,
                    posted_at=NOW(3),message='已完成交割处理' WHERE order_id=?
                    """,id);
                log(id,r.number(),"POSTED",switch(request.getResult()) {
                    case "FAILED" -> "失败回报已登记，差错待处理";
                    case "PARTIAL_SUCCESS" -> "部分成交已入账，剩余差错待处理";
                    default -> "成交已入账";
                },null);
            });
        } catch(RuntimeException e) {
            if(attempted[0]==null) throw e;
            boolean business=e instanceof BusinessException;
            if(!business) org.slf4j.LoggerFactory.getLogger(TradeChannel.class).error("渠道处理已回滚 orderId={}",id,e);
            tx.executeWithoutResult(status->{
                String reason=business && e.getMessage()!=null ? e.getMessage().substring(0,Math.min(e.getMessage().length(),300)) : "系统处理异常，已回滚，请核实后重试";
                int changed=db.update("""
                    UPDATE trade_channel_receipt SET state='REVIEW',attempts=attempts+1,next_attempt=NULL,message=?
                    WHERE order_id=? AND receipt_no=? AND state IN ('RECEIVED','WAIT_DATE','WAIT_NAV')
                    """,reason,id,attempted[0]);
                if(changed==1) log(id,attempted[0],"REVIEW",reason,null);
            });
        }
    }
    private void waitFor(long id,Saved row,String state,String message) {
        db.update("""
            UPDATE trade_channel_receipt SET state=?,attempts=attempts+1,message=?,next_attempt=DATE_ADD(NOW(3),INTERVAL 5 MINUTE)
            WHERE order_id=?
            """,state,message,id);
        if(!row.state().equals(state)) log(id,row.number(),state,message,null);
    }
}
