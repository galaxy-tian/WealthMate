package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.ClientTradePreviewResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.TradeOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** All fees are decimal fractions. A missing holding date must never be inferred from account opening. */
@Service
@RequiredArgsConstructor
class FundCharges {
    private final JdbcTemplate db;
    record Lot(long id, LocalDate acquired, BigDecimal remaining) {}
    record Split(long lot, BigDecimal units, int days, BigDecimal rate) {}
    record Charge(BigDecimal rate, BigDecimal fee, String note) {}

    private NavigableMap<Integer,BigDecimal> schedule(long product,long fund,String side) {
        var bands=new TreeMap<Integer,BigDecimal>();
        db.query("SELECT min_days, rate FROM trade_fund_tariff WHERE product_id=? AND fund_id=? AND direction=?",
                rs->{bands.put(rs.getInt(1),rs.getBigDecimal(2));},product,fund,side);
        if(!bands.isEmpty() && !bands.containsKey(0)) throw new BusinessException(409,"基金费率缺少基础档");
        return bands;
    }

    static List<Split> split(List<Lot> lots, NavigableMap<Integer,BigDecimal> bands, LocalDate day, BigDecimal units) {
        List<Split> result=new ArrayList<>();
        for(var lot:lots) {
            if(units.signum()==0) break;
            int age=Math.toIntExact(ChronoUnit.DAYS.between(lot.acquired(),day));
            if(age<0) break;
            BigDecimal used=units.min(lot.remaining());
            if(used.signum()>0) result.add(new Split(lot.id(),used,age,bands.floorEntry(age).getValue()));
            units=units.subtract(used);
        }
        if(units.signum()!=0) throw new BusinessException(409,"可核实的持有批次不足，请先核对份额来源");
        return result;
    }

    static Charge charge(BigDecimal amount,BigDecimal rate,String note) {
        return new Charge(rate,amount.multiply(rate).setScale(2,RoundingMode.HALF_UP),note);
    }

    private Charge quote(long product,long account,long fund,boolean buy,LocalDate day,BigDecimal amount,
                         BigDecimal units,BigDecimal fallback,Long delivery) {
        var bands=schedule(product,fund,buy?"BUY":"SELL");
        if(buy || bands.size()<2) {
            BigDecimal rate=bands.getOrDefault(0,fallback);
            return charge(amount,rate,bands.isEmpty()?"产品交易费率":"基金交易费率");
        }
        if(day==null) throw new BusinessException(409,"分档赎回需先补充预计确认日对应的交易日历");
        var lots=db.query("""
                SELECT id,acquired,remaining FROM trade_share_lot WHERE account_id=? AND fund_id=? AND remaining>0
                ORDER BY acquired,id
                """+(delivery==null?"":" FOR UPDATE"),
                (rs,i)->new Lot(rs.getLong(1),rs.getDate(2).toLocalDate(),rs.getBigDecimal(3)),account,fund);
        BigDecimal weighted=BigDecimal.ZERO;
        StringJoiner note=new StringJoiner("，","先进先出 ","");
        for(var s:split(lots,bands,day,units)) {
            weighted=weighted.add(s.units().multiply(s.rate()));
            note.add(s.units().stripTrailingZeros().toPlainString()+"份持有"+s.days()+"天 × "+s.rate().movePointRight(2).stripTrailingZeros().toPlainString()+"%");
            if(delivery!=null) {
                if(db.update("UPDATE trade_share_lot SET remaining=remaining-? WHERE id=? AND remaining>=?",s.units(),s.lot(),s.units())!=1)
                    throw new BusinessException(409,"持仓批次已变化，请重新核对");
                db.update("INSERT INTO trade_lot_use(delivery_id,lot_id,units,holding_days,rate) VALUES(?,?,?,?,?)",
                        delivery,s.lot(),s.units(),s.days(),s.rate());
            }
        }
        String explanation=note.length()>190?"按持有批次先进先出，分档明细已随交割保存":note.toString();
        return new Charge(weighted.divide(units,8,RoundingMode.HALF_UP),amount.multiply(weighted).divide(units,2,RoundingMode.HALF_UP),explanation);
    }

    // Use the confirmation date supplied by the channel, not today's date. A null delivery
    // keeps the quote read-only: no lot locks, allocations or share movements.
    BigDecimal previewCharge(TradeOrder order, long fund, ChannelReport.Leg leg, LocalDate date, BigDecimal fallback) {
        boolean buy = Set.of("BUY", "SUBSCRIBE").contains(leg.direction());
        return quote(order.getProductId(), order.getWealthAccountId(), fund, buy, date,
                leg.confirmedAmount(), leg.confirmedShare(), fallback, null).fee();
    }

    void preview(ClientTradePreviewResponse view,boolean buy) {
        if(view.getAllocations().isEmpty() || !view.getBlockingReasons().isEmpty()) return;
        if(!configured(view.getProductId(),buy?"BUY":"SELL")) return;
        BigDecimal sum=BigDecimal.ZERO;
        try {
            for(var part:view.getAllocations()) {
                var q=quote(view.getProductId(),view.getAccountId(),part.fundId(),buy,view.getSchedule()==null ? LocalDate.now(TradeCalendar.ZONE) : view.getSchedule().confirmDate(),part.amount(),part.shares(),view.getFeeRate(),null);
                view.getComponentRates().put(part.fundId(),q.rate());
                view.getComponentFees().put(part.fundId(),q.fee());
                view.getNotices().add(part.fundName()+" · "+q.note()+"，预计费用 "+q.fee()+" 元");
                sum=sum.add(q.fee());
            }
        } catch (BusinessException e) {view.getBlockingReasons().add(e.getMessage());return;}
        var rate=sum.divide(view.getAmount(),8,RoundingMode.HALF_UP);
        view.setFeeDescription("按各成分基金分别计费，显示综合费率");
        view.setFeeRate(rate);view.setDiscountedFeeRate(rate);view.setFeeWaived(sum.signum()==0);view.setEstimatedFee(sum);
        if(buy) view.setEstimatedTotalDebit(view.getAmount().add(sum));
        else view.setEstimatedConfirmAmount(view.getAmount().subtract(sum));
    }

    BigDecimal estimate(long product, Long account, long fund, String direction, BigDecimal amount,
                        BigDecimal shares, BigDecimal fallback) {
        var bands=schedule(product,fund,direction);
        if (bands.size()>1 && account!=null && shares!=null && shares.signum()>0)
            return quote(product,account,fund,false,LocalDate.now(),amount,shares,fallback,null).fee();
        // No lot allocation yet for a portfolio-wide plan. Reserve the highest applicable rate.
        return charge(amount,bands.values().stream().max(BigDecimal::compareTo).orElse(fallback),"").fee();
    }

    BigDecimal retryRate(TradeOrder original,Long fund) {
        var rates=db.queryForList("SELECT rate FROM trade_buy_quote WHERE order_id=? AND fund_id=?",BigDecimal.class,original.getId(),fund);
        return rates.isEmpty()?original.getClientFeeRate():rates.get(0);
    }

    boolean splitPurchase(TradeOrder original) {
        return db.queryForObject("SELECT COUNT(*) FROM trade_buy_quote WHERE order_id=?",Integer.class,original.getId())>0;
    }

    BigDecimal booked(TradeOrder original) {
        return db.queryForObject("""
            SELECT COALESCE(SUM(f.fee_amount),0) FROM fee_detail f JOIN trade_order o ON o.id=f.trade_order_id
            WHERE (o.id=? OR (o.original_order_id=? AND o.order_type='ERROR_RETRY'))
                AND f.account_id=? AND o.wealth_account_id=f.account_id
                AND f.fee_type IN ('SUBSCRIPTION_FEE','SUBSCRIPTION_REFUND','REDEMPTION_FEE')
            """,BigDecimal.class,original.getId(),original.getId(),original.getWealthAccountId());
    }

    boolean configured(long product,String side) {
        return db.queryForObject("SELECT COUNT(*) FROM trade_fund_tariff WHERE product_id=? AND direction=?",Integer.class,product,side)>0;
    }
    void freeze(long id, Map<Long,BigDecimal> rates) {
        rates.forEach((fund,rate)->db.update("INSERT INTO trade_buy_quote(order_id,fund_id,rate) VALUES(?,?,?)",id,fund,rate));
    }
    BigDecimal retained(TradeOrder order,BigDecimal filled) {
        if(filled.signum()==0) return BigDecimal.ZERO;
        var fees=db.queryForList("""
            SELECT ROUND(COALESCE(d.confirmed_amount,0)*q.rate,2) FROM trade_buy_quote q
            JOIN delivery_order d ON d.order_id=q.order_id AND d.fund_id=q.fund_id WHERE q.order_id=?
            """,BigDecimal.class,order.getId());
        return fees.isEmpty()?filled.multiply(order.getClientFeeRate()).setScale(2,RoundingMode.HALF_UP)
                : fees.stream().reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    Charge settle(TradeOrder order,DeliveryOrder d,BigDecimal fallback) {
        boolean buy=Set.of("BUY","SUBSCRIBE").contains(d.getDirection());
        var bound=db.queryForList("""
                SELECT COALESCE(x.actual_confirm_date,p.trade_date) FROM trade_pricing_order p
                LEFT JOIN trade_channel_confirmation x ON x.order_id=p.order_id WHERE p.order_id=?
                """,java.sql.Date.class,order.getId());
        LocalDate day=bound.isEmpty() ? (order.getSubmittedAt()==null ? LocalDate.now(TradeCalendar.ZONE) : order.getSubmittedAt().toLocalDate())
                : bound.get(0).toLocalDate();
        if(buy && schedule(order.getProductId(),d.getFundId(),"SELL").size()>1) {
            db.update("INSERT INTO trade_share_lot(account_id,fund_id,acquired,shares,remaining,delivery_id) VALUES(?,?,?,?,?,?)",
                    order.getWealthAccountId(),d.getFundId(),day,d.getConfirmedShare(),d.getConfirmedShare(),d.getId());
        }
        return quote(order.getProductId(),order.getWealthAccountId(),d.getFundId(),buy,day,
                d.getConfirmedAmount(),d.getConfirmedShare(),fallback,d.getId());
    }
}
