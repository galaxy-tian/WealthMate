package com.example.advisor.trade.service.impl;

import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.*;
import com.example.advisor.trade.mapper.*;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.support.LedgerTraceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Balance movements run in the order transaction, serialized on the wealth account. */
@Service
@RequiredArgsConstructor
public class TradeFunding {
    private final JdbcTemplate db;
    private final FundingCalendar calendar;
    private final TradeCalendar businessCalendar;
    private final WealthAccountMapper accounts;
    private final TradeOrderMapper orders;
    private final DeliveryOrderMapper deliveries;
    private final AccountLedgerService ledger;

    void bind(TradeOrder o) {
        if (calendar.enabled()) db.update("""
            INSERT INTO trade_funding_terms(order_id,arrival_days)
            SELECT ?,COALESCE((SELECT arrival_days FROM trade_funding_rule WHERE product_id=?),1)
            WHERE EXISTS (SELECT 1 FROM trade_order_item WHERE order_id=? AND direction IN ('SELL','REDEEM'))
            """,o.getId(),o.getProductId(),o.getId());
    }
    // Gross, fee and transfer to transit are one commit. No spendable cash until a voucher is accepted.
    BigDecimal defer(TradeOrder order, DeliveryOrder d, WealthAccount w, BigDecimal cash, BigDecimal fee) {
        if (!calendar.enabled()) return cash;
        var terms=db.queryForList("SELECT arrival_days FROM trade_funding_terms WHERE order_id=?",Integer.class,order.getId());
        if (terms.isEmpty()) return cash;
        var actual=db.queryForList("SELECT actual_confirm_date FROM trade_channel_confirmation WHERE order_id=?",LocalDate.class,order.getId());
        if (actual.size()!=1) throw new BusinessException(409,"缺少实际份额确认日，不能生成应收款");
        BigDecimal net=d.getConfirmedAmount().subtract(fee);
        if (net.signum()<0 || net.stripTrailingZeros().scale()>2) throw new BusinessException(409,"应收净额异常，请核对费用和成交金额");
        if (net.signum()==0) return cash;
        db.update("""
            INSERT INTO trade_receivable(delivery_id,order_id,account_id,confirmed_on,due_on,gross_amount,fee,net_amount)
            VALUES(?,?,?,?,?,?,?,?)
            """,d.getId(),order.getId(),w.getId(),actual.get(0),calendar.after(actual.get(0),terms.get(0)),d.getConfirmedAmount(),fee,net);
        ledger.createTransactionFlow(LedgerTraceContext.forDelivery(order,d,"TRANSIT"),w.getId(),w.getCustomerId(),order.getProductId(),
                "TRANSIT",net.negate(),cash,cash.subtract(net),"卖出净额转入在途，未增加可用资金");
        return cash.subtract(net);
    }
    void reserve(TradeOrder order, WealthAccount w, BigDecimal cost) {
        if (cost.signum()<=0) return;
        db.update("INSERT INTO trade_buy_reserve(order_id,amount) VALUES(?,?)",order.getId(),cost);
        moveReserve(order,w,cost,"STAGE_HOLD","调仓买入本金及预计费用冻结");
        save(w);
    }
    boolean hasReserve(long orderId) {
        return calendar.enabled() && db.queryForObject("SELECT COUNT(*) FROM trade_buy_reserve WHERE order_id=? AND released_at IS NULL",Integer.class,orderId)>0;
    }
    boolean hasReceivable(long orderId) {
        return calendar.enabled() && db.queryForObject("SELECT COUNT(*) FROM trade_receivable WHERE order_id=?",Integer.class,orderId)>0;
    }
    void release(TradeOrder order, WealthAccount w) {
        if (!calendar.enabled()) return;
        var amounts=db.queryForList("SELECT amount FROM trade_buy_reserve WHERE order_id=? AND released_at IS NULL FOR UPDATE",BigDecimal.class,order.getId());
        if (amounts.isEmpty()) return;
        db.update("UPDATE trade_buy_reserve SET released_at=NOW() WHERE order_id=?",order.getId());
        moveReserve(order,w,amounts.get(0).negate(),"STAGE_RELEASE","释放本单冻结，按实际成交结算");
    }
    private void moveReserve(TradeOrder order, WealthAccount w, BigDecimal delta, String type, String note) {
        var before=w.getAvailableCash();
        var after=before.subtract(delta);
        var frozen=w.getFrozenAmount().add(delta);
        if (after.signum()<0 || frozen.signum()<0) throw new BusinessException(409,"调仓资金或冻结余额不足");
        ledger.createTransactionFlow(LedgerTraceContext.forOrder(order,type),w.getId(),w.getCustomerId(),w.getProductId(),type,delta.negate(),before,after,note);
        w.setAvailableCash(after); w.setFrozenAmount(frozen);
    }
    private void save(WealthAccount w) {
        if (accounts.updateById(w)!=1) throw new BusinessException(409,"账户余额更新失败");
        ledger.createAssetSnapshot(w.getId());
    }
    public record Deposit(String voucher, BigDecimal amount, LocalDate paidOn) {}
    public record Result(String voucher, boolean duplicate, BigDecimal remaining, BigDecimal availableCash) {}
    static String validate(Deposit request, LocalDate confirmed, LocalDate today) {
        if (request==null || request.voucher()==null || !request.voucher().strip().matches("[A-Za-z0-9][A-Za-z0-9_-]{3,47}"))
            throw new BusinessException(400,"到账凭证号须为 4 至 48 位字母、数字、横线或下划线");
        if (request.amount()==null || request.amount().scale()>2 || request.amount().signum()<=0 || request.amount().compareTo(BigDecimal.TEN.pow(18))>=0)
            throw new BusinessException(400,"到账金额必须为正，最多两位小数");
        if (request.paidOn()==null || request.paidOn().isBefore(confirmed) || request.paidOn().isAfter(today))
            throw new BusinessException(409,"到账日不得早于实际份额确认日或晚于当前业务日");
        return request.voucher().strip().toUpperCase(Locale.ROOT);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
    public Result deposit(long deliveryId, Deposit request) {
        var actor=WorkspaceAccess.requireOperator();
        var rows=db.queryForList("SELECT account_id FROM trade_receivable WHERE delivery_id=?",Long.class,deliveryId);
        if (rows.size()!=1) throw new BusinessException(404,"未找到应收款");
        var w=accounts.lockById(rows.get(0));
        var d=deliveries.selectById(deliveryId);
        var o=orders.selectById(d.getOrderId());
        if (w==null || !w.getId().equals(d.getWealthAccountId()) || !w.getId().equals(o.getWealthAccountId()) || !w.getProductId().equals(o.getProductId()))
            throw new BusinessException(409,"凭证与原交易账户不匹配");
        var r=db.queryForObject("SELECT confirmed_on,net_amount-paid_amount FROM trade_receivable WHERE delivery_id=? AND order_id=? FOR UPDATE",
                (rs,n)->new Balance(rs.getObject(1,LocalDate.class),rs.getBigDecimal(2)),deliveryId,o.getId());
        String voucher=validate(request,r.confirmed(),calendar.now().toLocalDate());
        var saved=db.queryForList("SELECT COUNT(*) FROM trade_cash_receipt WHERE voucher=? AND delivery_id=? AND amount=? AND paid_on=? AND flow_id IS NOT NULL",
                Integer.class,voucher,deliveryId,request.amount(),request.paidOn());
        if (saved.get(0)==1) return new Result(voucher,true,r.remaining(),w.getAvailableCash());
        businessCalendar.postingTime(w.getId(),request.paidOn());
        if (request.amount().compareTo(r.remaining())>0) throw new BusinessException(409,"本次到账超过剩余在途金额 "+r.remaining()+" 元");
        try {
            db.update("INSERT INTO trade_cash_receipt(voucher,delivery_id,amount,paid_on,operator_id) VALUES(?,?,?,?,?)",
                    voucher,deliveryId,request.amount(),request.paidOn(),actor.id());
        } catch (DuplicateKeyException e) { throw new BusinessException(409,"凭证号已使用，交割单、金额或到账日与原记录不符"); }
        if (db.update("UPDATE trade_receivable SET paid_amount=paid_amount+? WHERE delivery_id=? AND net_amount-paid_amount>=?",
                request.amount(),deliveryId,request.amount())!=1) throw new BusinessException(409,"在途余额已变动，请刷新");
        BigDecimal before=w.getAvailableCash(),after=before.add(request.amount());
        var flow=ledger.createTransactionFlow(LedgerTraceContext.forDelivery(o,d,"ARRIVE:"+voucher),w.getId(),w.getCustomerId(),w.getProductId(),
                "CASH_ARRIVE",request.amount(),before,after,"卖出款到账 · "+voucher+" · "+request.paidOn());
        db.update("UPDATE trade_cash_receipt SET flow_id=? WHERE voucher=?",flow.getId(),voucher);
        w.setAvailableCash(after); save(w);
        return new Result(voucher,false,r.remaining().subtract(request.amount()),after);
    }
    private record Balance(LocalDate confirmed, BigDecimal remaining) {}
    public record Receipt(String voucher, LocalDate paidOn, BigDecimal amount, String flowNo) {}
    public record Line(long deliveryId,String deliveryNo,String fundCode,LocalDate confirmedOn,LocalDate dueOn,
                       BigDecimal gross,BigDecimal fee,BigDecimal net,BigDecimal paid,BigDecimal remaining,List<Receipt> receipts) {}
    public record Summary(String accountNo,BigDecimal availableCash,BigDecimal net,BigDecimal paid,BigDecimal remaining,List<Line> lines) {}
    public Summary summary(Long orderId) {
        if (!calendar.enabled()) return null;
        var lines=db.query("""
            SELECT r.delivery_id,d.delivery_no,f.fund_code,r.confirmed_on,r.due_on,r.gross_amount,r.fee,r.net_amount,r.paid_amount
            FROM trade_receivable r JOIN delivery_order d ON r.delivery_id=d.id JOIN fund f ON d.fund_id=f.id
            WHERE r.order_id=? ORDER BY r.delivery_id
            """,(rs,n)->new Line(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getObject(4,LocalDate.class),rs.getObject(5,LocalDate.class),
                rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getBigDecimal(8),rs.getBigDecimal(9),rs.getBigDecimal(8).subtract(rs.getBigDecimal(9)),
                new ArrayList<>()),orderId);
        if (lines.isEmpty()) return null;
        for (var line:lines) line.receipts().addAll(db.query("""
            SELECT c.voucher,c.paid_on,c.amount,f.flow_no FROM trade_cash_receipt c JOIN transaction_flow f ON f.id=c.flow_id
            WHERE c.delivery_id=? ORDER BY c.registered_at,c.voucher
            """,(rs,n)->new Receipt(rs.getString(1),rs.getObject(2,LocalDate.class),rs.getBigDecimal(3),rs.getString(4)),line.deliveryId()));
        var net=lines.stream().map(Line::net).reduce(BigDecimal.ZERO,BigDecimal::add);
        var paid=lines.stream().map(Line::paid).reduce(BigDecimal.ZERO,BigDecimal::add);
        var w=accounts.selectById(orders.selectById(orderId).getWealthAccountId());
        return new Summary(w.getAccountNo(),w.getAvailableCash(),net,paid,net.subtract(paid),lines);
    }
    public record Pending(long orderId, String orderNo, String accountNo, String productName,
                          LocalDate dueOn, BigDecimal net, BigDecimal paid, BigDecimal remaining) {}
    /** Account scope comes from the authenticated customer, never from request parameters. */
    public List<Pending> pendingForCustomer(long customerId) {
        if (!calendar.enabled()) return List.of();
        return db.query("""
            SELECT o.id,o.order_no,w.account_no,p.product_name,MIN(IF(r.net_amount>r.paid_amount,r.due_on,NULL)) due_date,
                   SUM(r.net_amount),SUM(r.paid_amount),SUM(r.net_amount-r.paid_amount) outstanding
            FROM trade_receivable r JOIN trade_order o ON o.id=r.order_id AND o.wealth_account_id=r.account_id
            JOIN wealth_account w ON w.id=r.account_id JOIN portfolio_product p ON p.id=w.product_id
            WHERE w.customer_id=? AND w.is_test_data=0 AND w.status IN ('ACTIVE','OPEN')
            GROUP BY o.id,o.order_no,w.account_no,p.product_name HAVING outstanding>0 ORDER BY due_date,o.id
            """,(rs,n)->new Pending(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getObject(5,LocalDate.class),
                rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getBigDecimal(8)),customerId);
    }
    BigDecimal inTransit(long accountId) {
        if (!calendar.enabled()) return BigDecimal.ZERO;
        return db.queryForObject("SELECT COALESCE(SUM(net_amount-paid_amount),0) FROM trade_receivable WHERE account_id=?",
            BigDecimal.class,accountId);
    }
}
