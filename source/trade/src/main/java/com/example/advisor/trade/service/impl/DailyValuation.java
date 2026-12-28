package com.example.advisor.trade.service.impl;

import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

import static java.math.BigDecimal.ZERO;

/**
 * Closing prices revalue confirmed fund units only. The remaining account balance includes
 * cash, holds and pending proceeds, which are managed by settlement, not by this job.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/operation/valuation")
@ConditionalOnProperty(name="advisor.unified",havingValue="true")
public class DailyValuation {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final AdviceBillingService billing;
    private final TradeCalendar calendar;
    public record Request(LocalDate date) {}
    public record Result(long runId, LocalDate date, int accounts, int products, int unchanged,
                         List<String> issues, BigDecimal marketChange) {}
    private record Lot(long fund, BigDecimal units, BigDecimal old, BigDecimal nav, String code) {
        BigDecimal marked() { return units.multiply(nav).setScale(6, RoundingMode.HALF_UP); }
    }
    private record Balance(BigDecimal daily, BigDecimal cumulative) {}
    private record Base(LocalDate date, BigDecimal nav) {}
    private record Part(long fund, BigDecimal weight, BigDecimal price, BigDecimal old) {}

    @GetMapping
    public ApiResponse<Map<String,Object>> status() {
        var data = new LinkedHashMap<String,Object>();
        data.put("businessDay",calendar.instructionTime().toLocalDate());
        data.put("latest",db.queryForObject("SELECT MAX(nav_date) FROM ua_nav",LocalDate.class));
        data.put("latestAccount",db.queryForObject("""
             SELECT MAX(a.asset_date) FROM wealth_account_asset a JOIN wealth_account w ON w.id=a.account_id
             WHERE w.status IN ('ACTIVE','OPEN') AND w.is_test_data=0
             """,LocalDate.class));
        data.put("latestProduct",db.queryForObject("""
             SELECT MAX(a.performance_date) FROM product_performance a JOIN portfolio_product p ON p.id=a.product_id
             WHERE p.status='LISTED'
             """,LocalDate.class));
        data.put("history",db.queryForList("""
                SELECT id,nav_date AS date, finished_at AS finishedAt,accounts,products,skipped,unchanged,issues
                FROM wm_close_run WHERE finished_at IS NOT NULL ORDER BY id DESC LIMIT 8
                """));
        return ApiResponse.ok(data);
    }

    @GetMapping("/products/{id}/source")
    public ApiResponse<Map<String,Object>> source(@PathVariable("id") long id) {
        return ApiResponse.ok(db.queryForMap("""
            SELECT EXISTS(SELECT 1 FROM ua_handoff WHERE product_id=?) AS handedOff,
                (SELECT MIN(performance_date) FROM product_performance WHERE product_id=?) AS firstDate,
                (SELECT nav FROM product_performance WHERE product_id=? ORDER BY performance_date LIMIT 1) AS firstNav,
                (SELECT MAX(performance_date) FROM product_performance WHERE product_id=?) AS lastDate,
                (SELECT MAX(run_id) FROM wm_close_product WHERE product_id=? AND nav_date=(
                  SELECT MAX(performance_date) FROM product_performance WHERE product_id=?)) AS runId
            """,id,id,id,id,id,id));
    }

    @GetMapping("/products/{id}/contributions")
    public ApiResponse<List<Map<String,Object>>> contributions(@PathVariable("id") long id) {
        return ApiResponse.ok(db.queryForList("""
            SELECT h.nav_date AS navDate, h.base_date AS baseDate, f.fund_name AS name,
                   (p.new_price/p.base_price-1) AS fundReturn,
                   p.weight/SUM(p.weight) OVER() * (p.new_price/p.base_price-1) AS contribution
            FROM wm_close_product h
            JOIN JSON_TABLE(h.components,'$[*]' COLUMNS(
                fid BIGINT PATH '$[0]',weight DECIMAL(14,8) PATH '$[1]',
                base_price DECIMAL(20,8) PATH '$[2]',new_price DECIMAL(20,8) PATH '$[3]'
            )) AS p ON TRUE
            JOIN ua_fund f ON f.id=p.fid
            WHERE h.product_id=? AND h.run_id=(SELECT MAX(run_id) FROM wm_close_product WHERE product_id=?)
            ORDER BY p.weight DESC,f.id
            """,id,id));
    }

    @PostMapping
    public ApiResponse<Result> run(@RequestBody Request req) {
        var actor=WorkspaceAccess.requireOperator();
        if (req.date()==null || req.date().isAfter(LocalDate.now(TradeCalendar.ZONE)))
            throw new BusinessException(400,"请选择已结束或当日的估值日期");
        return ApiResponse.ok(close(req.date(), actor.id()));
    }

    // Once the administrator enables this property, only new business days are picked up.
    // Corrections still use an operator-initiated rerun for an explicit audit trail.
    @Scheduled(cron="${wealthmate.close.cron:-}", zone="Asia/Shanghai")
    public void scheduled() {
        var date=db.queryForObject("SELECT MAX(nav_date) FROM ua_nav WHERE nav_date<=CURRENT_DATE", LocalDate.class);
        if (date!=null && !Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM wm_close_run WHERE nav_date=? AND finished_at IS NOT NULL AND skipped=0)",
                Boolean.class,date))) close(date,0);
    }

    private synchronized Result close(LocalDate date,long actor) {
        return tx.execute(status->{
            // Lock before opening a consistent read view, so a concurrent confirmation can never be lost.
            var accountIds=db.queryForList("SELECT id FROM wealth_account WHERE status IN ('ACTIVE','OPEN') AND is_test_data=0 ORDER BY id FOR UPDATE",Long.class);
            if(!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM ua_nav WHERE nav_date=?)",Boolean.class,date)))
                throw new BusinessException(409,"所选日期没有净值，请先导入");
            db.update("INSERT INTO wm_close_run(nav_date,operator_id) VALUES(?,?)",date,actor);
            long run=db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
            int accounts=0, products=0, unchanged=0;
            BigDecimal change=ZERO;
            var issues=new ArrayList<String>();
            for(long id:accountIds){
                int before=issues.size();
                var diff=markAccount(id,date,run,issues);
                if(diff!=null){ accounts++;change=change.add(diff); }
                else if(before==issues.size()) unchanged++;
                if (before==issues.size()) {
                    var reason=billing.accrueClose(id,date,run,actor);
                    if(reason!=null) issues.add("账户 "+id+" · 投顾费："+reason);
                }
            }
            for(long id:db.queryForList("SELECT id FROM portfolio_product WHERE status='LISTED' ORDER BY id FOR UPDATE", Long.class)){
                int before=issues.size();
                if(markProduct(id,date,run,issues)) products++;
                else if(before==issues.size()) unchanged++;
            }
            com.example.advisor.strategy.service.impl.StrategyDaily.close(db,date,run,issues);
            db.update("""
                UPDATE wm_close_run SET accounts=?,products=?,unchanged=?,skipped=?,issues=?,finished_at=CURRENT_TIMESTAMP(6) WHERE id=?
                """,accounts,products,unchanged,issues.size(),String.join("\n",issues),run);
            if (accounts+products>0) calendar.advanceAfterClose(date,run);
            return new Result(run,date,accounts,products,unchanged,issues,change);
        });
    }

    private BigDecimal markAccount(long account,LocalDate date,long run,List<String> issues) {
        String title="账户 "+account+" · ";
        LocalDate last=db.queryForObject("SELECT MAX(asset_date) FROM wealth_account_asset WHERE account_id=?",LocalDate.class,account);
        if(last!=null && date.isBefore(last)) {
            issues.add(title+"已有后续快照 "+last+"，不能用当前份额覆盖历史");return null;
        }
        var lots=db.query("""
            SELECT p.fund_id,p.share_amount,p.market_value,n.nav,f.fund_code
            FROM account_position p JOIN ua_fund f ON f.id=p.fund_id
            LEFT JOIN ua_nav n ON n.fund_id=p.fund_id AND n.nav_date=?
            WHERE p.wealth_account_id=? AND p.share_amount>0 ORDER BY p.fund_id
            """,(r,i)->new Lot(r.getLong(1),r.getBigDecimal(2),r.getBigDecimal(3),r.getBigDecimal(4),r.getString(5)),date,account);
        for(var line:lots)if(line.nav()==null||line.nav().signum()<=0){
            issues.add(title+"缺少 "+line.code()+" 的有效净值，保留原估值");return null;
        }
        var diff=lots.stream().map(l->l.marked().subtract(l.old())).reduce(ZERO,BigDecimal::add);
        var market=lots.stream().map(Lot::marked).reduce(ZERO,BigDecimal::add);
        var values=db.query("""
            SELECT daily_income,accumulated_income FROM wealth_account_asset
            WHERE account_id=? AND asset_date<=? ORDER BY asset_date DESC LIMIT 1
            """,(r,i)->new Balance(r.getBigDecimal(1),r.getBigDecimal(2)),account,date);
        var prior=values.isEmpty()?new Balance(ZERO,ZERO):values.get(0);
        var cumulative=prior.cumulative().add(diff);
        var daily=(date.equals(last)?prior.daily():ZERO).add(diff);
        var total=db.queryForObject("SELECT total_asset FROM wealth_account WHERE id=?",BigDecimal.class,account).add(diff);
        if(total.signum()<0){issues.add(title+"资产账面余额异常，待核对");return null;}
        if(date.equals(last) && lots.stream().allMatch(l->l.marked().compareTo(l.old())==0)
             && Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM wm_close_balance b
                 WHERE b.account_id=? AND b.nav_date=? AND b.total_asset=? AND b.market_value=?
                 AND b.run_id=(SELECT MAX(run_id) FROM wm_close_balance WHERE account_id=? AND nav_date=?)
                 AND (SELECT COUNT(*) FROM wm_close_position cp JOIN account_position p
                   ON p.fund_id=cp.fund_id AND p.wealth_account_id=cp.account_id
                   WHERE cp.run_id=b.run_id AND cp.account_id=b.account_id AND p.share_amount=cp.shares AND p.market_value=cp.market_value)=?)
                """,Boolean.class,account,date,total,market,account,date,lots.size()))) return null;
        for(var line:lots) {
            var delta=line.marked().subtract(line.old());
            db.update("""
                INSERT INTO wm_close_position(run_id,account_id,fund_id,nav_date,shares,price,market_value,change_amount)
                VALUES(?,?,?,?,?,?,?,?)
                """,run,account,line.fund(),date,line.units(),line.nav(),line.marked(),delta);
            if(delta.signum()==0) continue;
            db.update("UPDATE account_position SET market_value=? WHERE wealth_account_id=? AND fund_id=?",
                    line.marked(),account,line.fund());
            // Corrections adjust only this job's entry. Existing imported DAILY rows and fee records stay intact.
            int rows=db.update("""
                UPDATE income_detail SET income_amount=income_amount+?,accumulated_income=?
                WHERE account_id=? AND income_date=? AND fund_id=? AND income_type='NAV_REVALUE'
                """,delta,cumulative,account,date,line.fund());
            if(rows==0) db.update("""
                INSERT INTO income_detail(account_id,product_id,fund_id,income_date,income_type,income_amount,accumulated_income)
                SELECT id,product_id,?,?,'NAV_REVALUE',?,? FROM wealth_account WHERE id=?
                """,line.fund(),date,delta,cumulative,account);
        }
        db.update("UPDATE wealth_account SET total_asset=? WHERE id=?",total,account);
        db.update("""
            INSERT INTO wealth_account_asset(account_id,asset_date,total_asset,available_amount,frozen_amount,market_value,daily_income,accumulated_income)
            SELECT id,?,total_asset,available_cash,frozen_amount,?,?,? FROM wealth_account WHERE id=?
            ON DUPLICATE KEY UPDATE total_asset=VALUES(total_asset),available_amount=VALUES(available_amount),
            frozen_amount=VALUES(frozen_amount),market_value=VALUES(market_value),daily_income=VALUES(daily_income),
            accumulated_income=VALUES(accumulated_income)
            """,date,market,daily,cumulative,account);
        db.update("""
            INSERT INTO wm_close_balance(run_id,account_id,nav_date,total_asset,daily_income,accumulated_income,market_value)
            VALUES(?,?,?,?,?,?,?)
            """,run,account,date,total,daily,cumulative,market);
        return diff;
    }

    /** Product benchmark is a separately priced target-weight portfolio; never use a customer's cash flows. */
    private boolean markProduct(long product,LocalDate date,long run,List<String> issues) {
        String title="产品 "+product+" · ";
        var last=db.queryForObject("SELECT MAX(performance_date) FROM product_performance WHERE product_id=?",LocalDate.class,product);
        if(last==null){issues.add(title+"缺少初始净值");return false;}
        if(date.isBefore(last)){ issues.add(title+"已有后续净值 "+last+"，未覆盖历史");return false; }
        if(date.equals(last) && !Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM wm_close_product WHERE product_id=? AND nav_date=?)",Boolean.class,product,date)))
            return false; // Published opening or imported performance. Never replace with a model estimate.
        var previous=db.query("""
            SELECT performance_date,nav FROM product_performance WHERE product_id=? AND performance_date<?
            ORDER BY performance_date DESC LIMIT 1
            """,(r,i)->new Base(r.getObject(1,LocalDate.class),r.getBigDecimal(2)),product,date);
        if(previous.isEmpty() || previous.get(0).nav().signum()<=0){issues.add(title+"缺少上一期净值");return false;}
        var base=previous.get(0);
        var parts=db.query("""
            SELECT h.fund_id,h.target_weight,n.nav,a.nav FROM portfolio_holding h
            LEFT JOIN ua_nav n ON n.fund_id=h.fund_id AND n.nav_date=?
            LEFT JOIN ua_nav a ON a.fund_id=h.fund_id AND a.nav_date=?
            WHERE h.product_id=? AND h.target_weight>0 ORDER BY h.fund_id
            """,(r,i)->new Part(r.getLong(1),r.getBigDecimal(2),r.getBigDecimal(3),r.getBigDecimal(4)),date,base.date(),product);
        var sum=parts.stream().map(Part::weight).reduce(ZERO,BigDecimal::add);
        if(sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.0001"))>0
              && sum.subtract(BigDecimal.valueOf(100)).abs().compareTo(new BigDecimal("0.01"))>0){
            issues.add(title+"目标权重不完整");return false;
        }
        var gain=ZERO;
        var details=new StringJoiner(",","[","]");
        for(var p:parts){
            if(p.old()==null||p.price()==null||p.old().signum()<=0||p.price().signum()<=0){
                issues.add(title+"成分基金 "+p.fund()+" 缺少可比净值");return false;
            }
            gain=gain.add(p.weight().multiply(p.price().divide(p.old(),14,RoundingMode.HALF_UP).subtract(BigDecimal.ONE)));
            details.add("["+p.fund()+","+p.weight()+","+p.old()+","+p.price()+"]");
        }
        var ret=gain.divide(sum,12,RoundingMode.HALF_UP);
        var nav=base.nav().multiply(BigDecimal.ONE.add(ret)).setScale(6,RoundingMode.HALF_UP);
        if(date.equals(last) && Boolean.TRUE.equals(db.queryForObject("""
             SELECT EXISTS(SELECT 1 FROM wm_close_product WHERE product_id=? AND nav_date=? AND nav=?
              AND components=CAST(? AS JSON) AND run_id=(SELECT MAX(run_id) FROM wm_close_product WHERE product_id=? AND nav_date=?))
             """,Boolean.class,product,date,nav,details.toString(),product,date))) return false;
        var start=db.queryForObject("SELECT nav FROM product_performance WHERE product_id=? ORDER BY performance_date LIMIT 1",BigDecimal.class,product);
        if(start==null||start.signum()<=0){issues.add(title+"首期净值无效");return false;}
        db.update("""
            INSERT INTO product_performance(product_id,performance_date,nav,daily_return,cumulative_return)
            VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE nav=VALUES(nav),daily_return=VALUES(daily_return),cumulative_return=VALUES(cumulative_return)
            """,product,date,nav,ret,nav.divide(start,10,RoundingMode.HALF_UP).subtract(BigDecimal.ONE));
        db.update("""
            INSERT INTO wm_close_product(run_id,product_id,nav_date,base_date,base_nav,nav,components)
            VALUES(?,?,?,?,?,?,?)
            """,run,product,date,base.date(),base.nav(),nav,details.toString());
        return true;
    }
}
