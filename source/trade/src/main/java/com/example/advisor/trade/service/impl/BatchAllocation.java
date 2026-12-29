package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.trade.entity.*;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

import static java.math.BigDecimal.ZERO;
import static java.math.RoundingMode.HALF_UP;

/** A product defines the eligible universe and the approved weights. Only an account owns
 * shares and spendable cash. Use this calculation for estimates, generation and preflight. */
@Service
@RequiredArgsConstructor
class BatchAllocation {
    private final JdbcTemplate db;
    private final TradeCalendar calendar;
    private final WealthAccountMapper accounts;
    private final AccountPositionMapper positions;
    private final PortfolioProductRuleMapper feeRules;
    private final FundCharges charges;

    record Leg(Long fund, BigDecimal current, BigDecimal target, String side,
               BigDecimal amount, BigDecimal sellUnits, BigDecimal fee) {}
    record Plan(WealthAccount account, Set<Long> held, String excluded, BigDecimal asset,
                BigDecimal fees, List<Leg> legs) {
        boolean eligible() { return excluded==null; }
        BigDecimal sum(String side) {
            return legs.stream().filter(l->side.equals(l.side())).map(Leg::amount).reduce(ZERO,BigDecimal::add);
        }
    }
    record Batch(LocalDate date, List<Plan> plans) {
        List<Plan> eligible() { return plans.stream().filter(Plan::eligible).toList(); }
    }
    private record Book(LocalDate date, Map<Long,BigDecimal> prices, Set<Long> pending,
                        BigDecimal buyRate, BigDecimal sellRate, boolean tariffs) {}

    // A newly saved strategy suggestion can omit funds that did not cross its signal threshold.
    // The approval snapshot must still have a complete target vector, including zero-weight exits.
    static Map<Long,BigDecimal> targets(List<RebalanceTaskDetail> details, List<RebalanceComparisonSnapshot> snapshots) {
        Map<Long,BigDecimal> result=new TreeMap<>();
        for (var s:snapshots) if(s.getTargetWeight()!=null) result.put(s.getFundId(),s.getTargetWeight());
        for (var d:details) result.put(d.getFundId(),d.getNewWeight());
        return result;
    }
    static boolean valid(Map<Long,BigDecimal> weights) {
        return !weights.isEmpty() && weights.values().stream().noneMatch(w->w==null || w.signum()<0)
                && weights.values().stream().reduce(ZERO,BigDecimal::add).compareTo(BigDecimal.ONE)==0;
    }
    Map<Long,BigDecimal> approved(Long task, Long product) {
        Map<Long,BigDecimal> weights=new TreeMap<>();
        db.query("""
            SELECT x.fund_id,x.target_weight FROM trade_review_version v
            JOIN JSON_TABLE(v.snapshot,'$.details[*]' COLUMNS(
                fund_id BIGINT PATH '$.fundId', target_weight DECIMAL(10,6) PATH '$.after'
            )) x ON TRUE
            WHERE v.task_id=? AND v.revision=(SELECT MAX(revision) FROM trade_review_version WHERE task_id=?)
              AND v.account_rebalance_id IS NULL AND JSON_EXTRACT(v.snapshot,'$.product')=?
            """,rs->{weights.put(rs.getLong(1),rs.getBigDecimal(2));},task,task,product);
        if(!valid(weights)) throw new BusinessException(409,"送审版本缺少完整目标权重，请重新发起调仓");
        return weights;
    }

    Batch screen(long product, Set<Long> standard, Map<Long,BigDecimal> weights, boolean lock) {
        var all=accounts.selectList(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getProductId,product).orderByAsc(WealthAccount::getId).last(lock,"FOR UPDATE"));
        var day=calendar.instructionTime().toLocalDate();
        if(all.isEmpty()) return new Batch(day,List.of());
        Map<Long,Map<Long,AccountPosition>> lots=new HashMap<>();
        for(var p:positions.selectList(new LambdaQueryWrapper<AccountPosition>()
                .in(AccountPosition::getWealthAccountId,all.stream().map(WealthAccount::getId).toList())
                .orderByAsc(AccountPosition::getWealthAccountId, AccountPosition::getFundId).last(lock,"FOR UPDATE"))) {
            if(p.getShareAmount().signum()>0)
                lots.computeIfAbsent(p.getWealthAccountId(),key->new TreeMap<>()).put(p.getFundId(),p);
        }
        Book book=book(product,day);
        return new Batch(day,all.stream().map(a->plan(book,a,lots.getOrDefault(a.getId(),Map.of()),standard,weights)).toList());
    }
    private Book book(long product, LocalDate day) {
        Map<Long,BigDecimal> prices=new HashMap<>();
        db.query("""
            SELECT n.fund_id,n.nav FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id
            WHERE n.nav_date=? AND n.nav>0 AND f.status=1
            """,rs->{prices.put(rs.getLong(1),rs.getBigDecimal(2));},day);
        var pending=db.queryForList("""
            SELECT DISTINCT wealth_account_id FROM trade_order
            WHERE product_id=? AND status IN ('SUBMITTED','PROCESSING','EXECUTING')
            """,Long.class,product);
        return new Book(day,prices,new HashSet<>(pending),TradeFeeRates.resolve(feeRules,product,"BUY"),
                TradeFeeRates.resolve(feeRules,product,"SELL"),charges.configured(product,"BUY") || charges.configured(product,"SELL"));
    }
    private Plan plan(Book book, WealthAccount a, Map<Long,AccountPosition> lots,
                      Set<Long> standard, Map<Long,BigDecimal> weights) {
        try {
            if(!"ACTIVE".equals(a.getStatus()) || Boolean.TRUE.equals(a.getIsTestData()))
                throw new BusinessException(409,"非有效业务账户");
            if (standard.isEmpty() || !lots.keySet().equals(standard))
                throw new BusinessException(409,"实际持仓与调仓前基金清单不符");
            if (!valid(weights) || !weights.keySet().containsAll(standard))
                throw new BusinessException(409,"目标配置不完整");
            if (book.pending().contains(a.getId())) throw new BusinessException(409,"有在途委托，待交割后复核");
            for (var fund:weights.keySet()) {
                var price=book.prices().get(fund);
                if (price==null) throw new BusinessException(409,book.date()+" 基金 #"+fund+" 停用或缺少有效净值");
                var p=lots.get(fund);
                // Imported balances can be rounded to cents. Larger mismatches require revaluation.
                if(p!=null && (p.getMarketValue().signum()<0 ||
                        p.getShareAmount().multiply(price).subtract(p.getMarketValue()).abs().compareTo(new BigDecimal("0.01"))>0))
                    throw new BusinessException(409,"基金 #"+fund+" 持仓市值与 "+book.date()+" 净值不符，请先估值");
            }
            return allocate(book,a,lots,weights);
        } catch (BusinessException ex) {
            return new Plan(a,lots.keySet(),ex.getMessage(),ZERO,ZERO,List.of());
        }
    }
    private Plan allocate(Book book, WealthAccount a, Map<Long,AccountPosition> lots, Map<Long,BigDecimal> weights) {
        // No frozen principal or unsettled proceeds enter the budget.
        BigDecimal cash=a.getAvailableCash().setScale(2,RoundingMode.DOWN);
        BigDecimal market=lots.values().stream().map(p->p.getMarketValue().setScale(2,HALF_UP)).reduce(ZERO,BigDecimal::add);
        BigDecimal asset=market.add(cash).min(a.getTotalAsset().subtract(a.getFrozenAmount()).setScale(2,RoundingMode.DOWN));
        if(cash.signum()<0 || asset.signum()<=0 || a.getFrozenAmount().signum()<0)
            throw new BusinessException(409,"可调资产不足或账户余额异常");
        // Reduce the invested base until the resulting buy and sell fees are covered. Staged
        // proceeds still cannot be spent until the cash voucher has been posted by FundingPreflight.
        BigDecimal base=asset;
        for(int i=0;i<16 && base.signum()>0;i++){
            BigDecimal fees=ZERO, cumulative=ZERO, prior=ZERO;
            List<Leg> legs=new ArrayList<>();
            for (var entry:weights.entrySet()) {
                Long fund=entry.getKey();
                var position=lots.get(fund);
                var current=position==null?ZERO:position.getMarketValue().setScale(2,HALF_UP);
                cumulative=cumulative.add(entry.getValue());
                var next=base.multiply(cumulative).setScale(2,HALF_UP);
                var target=next.subtract(prior);
                prior=next;
                var delta=target.subtract(current);
                String side=delta.signum()>0?"BUY":delta.signum()<0?"SELL":"HOLD";
                var amount=delta.abs();
                BigDecimal units=null,fee=ZERO;
                if(delta.signum()!=0) {
                    var rate=delta.signum()>0?book.buyRate():book.sellRate();
                    if(delta.signum()<0) {
                        // A full exit is always by shares, avoiding a rounding oversell.
                        units=target.signum()==0?position.getShareAmount():amount.divide(book.prices().get(fund),6,HALF_UP);
                        if(units.signum()<=0 || units.compareTo(position.getShareAmount())>0)
                            throw new BusinessException(409,"基金 #"+fund+" 可卖份额不足");
                        amount=units.multiply(book.prices().get(fund)).setScale(2,HALF_UP);
                    }
                    fee=book.tariffs()?charges.estimate(a.getProductId(),a.getId(),fund,side,amount,units,rate)
                            :amount.multiply(rate).setScale(2,HALF_UP);
                    fees=fees.add(fee);
                }
                legs.add(new Leg(fund,current,target,side,amount,units,fee));
            }
            var plan=new Plan(a,lots.keySet(),null,asset,fees,legs);
            var buy=plan.sum("BUY");
            var sell=plan.sum("SELL");
            if (buy.add(sell).signum()==0) throw new BusinessException(409,"已达到目标配置，无需制单");
            var gap=buy.add(fees).subtract(cash).subtract(sell).max(base.add(fees).subtract(asset));
            if (gap.signum()<=0) return plan;
            base=base.subtract(gap);
        }
        throw new BusinessException(409,"可调资产不足以覆盖交易费用");
    }

    // Recheck after locking the account. A created order must not silently switch direction
    // or trade stale amounts if another order or valuation changed the underlying holdings.
    void check(TradeOrder order, WealthAccount account, List<TradeOrderItem> rows, LocalDate day, FundingPreflight.Stage stage) {
        var weights=approved(order.getTaskId(),order.getProductId());
        Map<Long,AccountPosition> lots=new TreeMap<>();
        for (var p:positions.selectList(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId,account.getId()).gt(AccountPosition::getShareAmount,ZERO))) lots.put(p.getFundId(),p);
        var plan=plan(book(order.getProductId(),day),account,lots,lots.keySet(),weights);
        if (!plan.eligible()) throw new BusinessException(409,plan.excluded());
        boolean second=stage!=null && stage.buyId()==order.getId();
        var expected=plan.legs().stream().filter(l->l.amount().signum()>0)
                .filter(l->stage==null || (second?"BUY":"SELL").equals(l.side())).toList();
        if ((!second && expected.size()!=rows.size()) || rows.stream().anyMatch(i->expected.stream().noneMatch(l->
                l.fund().equals(i.getFundId()) && l.side().equals(i.getDirection()) &&
                (second ? l.amount().compareTo(i.getAmount())>=0 : l.amount().compareTo(i.getAmount())==0)
                && (l.sellUnits()==null ? i.getShareAmount()==null || i.getShareAmount().signum()==0 :
                    i.getShareAmount()!=null && l.sellUnits().compareTo(i.getShareAmount())==0))))
            throw new BusinessException(409,"持仓、可用资金或费率已变化，请驳回原单并重新制单");
    }
}
