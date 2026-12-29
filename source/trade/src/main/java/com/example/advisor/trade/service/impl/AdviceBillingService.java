package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.support.LedgerTraceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Daily accruals are not debits. Collection locks the account and the whole closed period. */
@Service
@RequiredArgsConstructor
public class AdviceBillingService {
    private final JdbcTemplate db;
    private final WealthAccountMapper accounts;
    private final AccountLedgerService ledger;

    public record Request(Long accountId, LocalDate day, BigDecimal expectedFee) {}
    public record Day(LocalDate day, BigDecimal base, BigDecimal accrued, boolean saved,
                      String sourceMode, Integer ruleRevision, Long runId) {}
    public record Bill(Long accountId,String accountNo,LocalDate start,LocalDate end,BigDecimal rate,
                       BigDecimal total, BigDecimal cash, String state, List<Day> days) {}
    record Policy(LocalDate start,int months,BigDecimal rate) {}

    static BigDecimal amount(BigDecimal base,BigDecimal rate,LocalDate day) {
        return base.multiply(rate).divide(BigDecimal.valueOf(day.lengthOfYear()),12,RoundingMode.HALF_UP);
    }

    private LocalDate cycleEnd(LocalDate day,int months) {
        var ym=YearMonth.from(day);
        return ym.minusMonths((ym.getMonthValue()-1)%months).plusMonths(months-1).atEndOfMonth();
    }

    private boolean alreadyBilled(long id,LocalDate start,LocalDate end) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM fee_detail WHERE account_id=? AND fee_date BETWEEN ? AND ?
              AND fee_type IN ('ADVISORY_FEE','SERVICE_FEE') AND status IN ('DEBITED','CHARGED')
              AND COALESCE(source_type,'')<>'ADVISORY_BILL')
            """,Boolean.class,id,start,end));
    }

    private void trace(long id,LocalDate date,long actor,Long run) {
        db.update("""
            INSERT INTO wm_accrual_source(accrual_id,source_mode,rule_revision,run_id,actor_id,asset_base,accrued)
            SELECT a.id,?,COALESCE((SELECT MAX(revision) FROM wm_rule_version r
                WHERE r.product_id=a.product_id AND r.status='ACTIVE'),0),?,?,a.asset_base,a.accrued
            FROM trade_advice_accrual a WHERE a.account_id=? AND a.fee_day=?
            """,run==null?"MANUAL":"CLOSE",run,actor,id,date);
    }

    /** Caller holds the account lock and has written the matching snapshot. Accrual never debits cash. */
    public String accrueClose(long id,LocalDate date,long run,long actor) {
        var policy=db.query("""
            SELECT p.effective_from,p.cycle_months,p.annual_rate FROM wealth_account w
            JOIN trade_fee_policy p ON p.product_id=w.product_id WHERE w.id=?
            """,(r,i)->new Policy(r.getDate(1).toLocalDate(),r.getInt(2),r.getBigDecimal(3)),id);
        if (policy.isEmpty()) return "未配置投顾费政策，未计提";
        var p=policy.get(0);
        if (date.isBefore(p.start())) return "早于计费生效日，未计提";
        if (alreadyBilled(id,date,date)) return "本日已有独立服务费扣款，未重复计提";
        var base=db.queryForObject("SELECT total_asset FROM wealth_account_asset WHERE account_id=? AND asset_date=?",
                BigDecimal.class,id,date);
        if (base==null || base.signum()<0) return "缺少有效资产，未计提";
        var fee=amount(base,p.rate(),date);
        var end=cycleEnd(date,p.months());
        var entries=db.queryForList("""
            SELECT a.*, (SELECT source_mode FROM wm_accrual_source s WHERE s.accrual_id=a.id ORDER BY id DESC LIMIT 1) AS source_mode
            FROM trade_advice_accrual a WHERE a.account_id=? AND a.fee_day=? FOR UPDATE
            """,id,date);
        if (entries.isEmpty()) {
            db.update("""
                 INSERT INTO trade_advice_accrual(account_id,product_id,fee_day,cycle_end,asset_base,annual_rate,day_count,accrued,created_by)
                 SELECT id,product_id,?,?,?,?,?,?,? FROM wealth_account WHERE id=?
                 """,date,end,base,p.rate(),date.lengthOfYear(),fee,actor,id);
        } else {
            var row=entries.get(0);
            if (!end.toString().equals(row.get("cycle_end").toString()) ||
                    p.rate().compareTo((BigDecimal)row.get("annual_rate"))!=0) return "已计提规则有变化，需复核";
            if (base.compareTo((BigDecimal)row.get("asset_base"))==0) return null;
            if (row.get("charged_at")!=null || !"CLOSE".equals(row.get("source_mode")))
                return "已扣款或人工计提的基数有变化，保留旧记录，需复核";
            db.update("UPDATE trade_advice_accrual SET asset_base=?,accrued=? WHERE id=? AND charged_at IS NULL",
                    base,fee,row.get("id"));
        }
        trace(id,date,actor,run);
        return null;
    }

    public List<Map<String,Object>> search(String keyword) {
        return db.queryForList("""
            SELECT w.id AS accountId,w.account_no AS accountNo,p.product_name AS productName,
              f.effective_from AS effectiveFrom,f.cycle_months AS months,f.annual_rate AS annualRate
            FROM trade_fee_policy f JOIN wealth_account w ON f.product_id=w.product_id
            JOIN portfolio_product p ON p.id=w.product_id
            WHERE w.is_test_data=0 AND (LOCATE(?,w.account_no)>0 OR LOCATE(?,p.product_name)>0)
            ORDER BY w.account_no LIMIT 100
            """, keyword.trim(),keyword.trim());
    }

    private WealthAccount account(Request r,boolean lock) {
        if (r.accountId()==null || r.day()==null || r.day().isAfter(LocalDate.now()))
            throw new BusinessException(400,"请选择账户和不晚于今天的计提日期");
        WealthAccount a=lock ? accounts.lockById(r.accountId()) : accounts.selectById(r.accountId());
        if (a==null || Boolean.TRUE.equals(a.getIsTestData()) || !Set.of("OPEN","ACTIVE").contains(a.getStatus()))
            throw new BusinessException(409,"账户不可用");
        return a;
    }

    private Bill calculate(Request r,WealthAccount a) {
        var policies=db.query("""
            SELECT effective_from,cycle_months,annual_rate FROM trade_fee_policy WHERE product_id=?
            """, (rs,i)->new Policy(rs.getDate(1).toLocalDate(),rs.getInt(2),rs.getBigDecimal(3)),a.getProductId());
        if (policies.size()!=1) throw new BusinessException(409,"该产品未开通按期计费");
        var policy=policies.get(0);
        var ym=YearMonth.from(r.day());
        var first=ym.minusMonths((ym.getMonthValue()-1)%policy.months());
        LocalDate end=cycleEnd(r.day(),policy.months());
        LocalDate firstSnapshot=db.queryForObject("SELECT MIN(asset_date) FROM wealth_account_asset WHERE account_id=?",LocalDate.class,a.getId());
        LocalDate opened=a.getCreatedAt().toLocalDate();
        if(firstSnapshot!=null && firstSnapshot.isBefore(opened)) opened=firstSnapshot;
        LocalDate start=Collections.max(List.of(first.atDay(1),policy.start(),opened));
        if (r.day().isBefore(start)) throw new BusinessException(409,"选择日期早于开户或计费生效日");
        Map<LocalDate,BigDecimal> assets=new HashMap<>();
        db.query("SELECT asset_date,total_asset FROM wealth_account_asset WHERE account_id=? AND asset_date BETWEEN ? AND ?",
                rs->{var date=rs.getDate(1).toLocalDate(); if(assets.put(date,rs.getBigDecimal(2))!=null)
                    throw new BusinessException(409,"同一日期存在多份资产快照");},a.getId(),start,r.day());
        var entries=db.queryForList("""
            SELECT a.*,s.source_mode,s.rule_revision,s.run_id FROM trade_advice_accrual a
            LEFT JOIN wm_accrual_source s ON s.id=(SELECT MAX(id) FROM wm_accrual_source WHERE accrual_id=a.id)
            WHERE a.account_id=? AND a.fee_day BETWEEN ? AND ? ORDER BY a.fee_day
            """,a.getId(),start,r.day());
        Map<LocalDate,Day> saved=new HashMap<>();
        int collected=0;
        for(var row:entries) {
            var date=LocalDate.parse(row.get("fee_day").toString());
            if (!end.toString().equals(row.get("cycle_end").toString()) || policy.rate().compareTo((BigDecimal)row.get("annual_rate"))!=0
                    || !a.getProductId().equals(((Number)row.get("product_id")).longValue()))
                throw new BusinessException(409,"已计提规则发生变化，请复核原期间");
            if(row.get("charged_at")!=null) collected++;
            var base=(BigDecimal)row.get("asset_base");
            if (row.get("charged_at")==null && (assets.get(date)==null || base.compareTo(assets.get(date))!=0))
                throw new BusinessException(409,"已计提资产与当前快照不符，需复核");
            saved.put(date,new Day(date,base,(BigDecimal)row.get("accrued"),true,
                    (String)row.get("source_mode"),(Integer)row.get("rule_revision"),(Long)row.get("run_id")));
        }
        List<Day> days=new ArrayList<>();
        for(LocalDate day=start;!day.isAfter(r.day());day=day.plusDays(1)) {
            BigDecimal base=assets.get(day);
            if(saved.containsKey(day)) days.add(saved.get(day));
            else if(base==null || base.signum()<0) days.add(new Day(day,null,null,false,null,null,null));
            else days.add(new Day(day,base,amount(base,policy.rate(),day),false,null,null,null));
        }
        if(collected!=0 && collected!=days.size()) throw new BusinessException(409,"存在部分扣收记录，需复核原账");
        boolean missing=days.stream().anyMatch(d->d.base()==null);
        BigDecimal total=missing ? null : days.stream().map(Day::accrued).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.HALF_UP);
        String state=collected>0 ? "PAID" : missing ? "MISSING" : days.size()!=saved.size() ? "DRAFT"
                : !r.day().equals(end) || !end.isBefore(LocalDate.now()) ? "OPEN" : "READY";
        return new Bill(a.getId(),a.getAccountNo(),start,end,policy.rate(),total,a.getAvailableCash(),state,days);
    }

    @Transactional(readOnly=true)
    public Bill preview(Request r) {return calculate(r,account(r,false));}

    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public Bill post(Request r,boolean collect) {
        var actor = com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator();
        WealthAccount a=account(r,true);
        Bill b=calculate(r,a);
        if ("MISSING".equals(b.state())) throw new BusinessException(409,"缺少有效资产快照，未计提、未扣款");
        if (r.expectedFee()==null || b.total().compareTo(r.expectedFee())!=0) throw new BusinessException(409,"金额变化，请重新查询核对");
        if ("PAID".equals(b.state())) return b;
        if (alreadyBilled(a.getId(),b.start(),r.day()))
            throw new BusinessException(409,"期间已有独立服务费扣款，请复核，未重复计费");
        if (!collect) {
            for (Day d:b.days()) if(!d.saved()) {
                db.update("""
                INSERT INTO trade_advice_accrual(account_id,product_id,fee_day,cycle_end,asset_base,annual_rate,day_count,accrued,created_by)
                VALUES(?,?,?,?,?,?,?,?,?)
                """,a.getId(),a.getProductId(),d.day(),b.end(),d.base(),b.rate(),d.day().lengthOfYear(),d.accrued(),actor.id());
                trace(a.getId(),d.day(),actor.id(),null);
            }
        } else {
            if(!"READY".equals(b.state())) throw new BusinessException(409,"请先完成已结束期间的全部计提，并选择该期间最后一日");
            if(b.cash().compareTo(b.total())<0 || a.getTotalAsset().compareTo(b.total())<0)
                throw new BusinessException(409,"可用资金不足，已保留计提，未扣款");
            Long flowId=null;
            if(b.total().signum()>0) {
                String key="ADVICE:"+a.getId()+":"+b.end();
                var trace=new LedgerTraceContext(null,null,key,"ADVISORY_BILL",a.getId(),a.getId(),null,null,null,key);
                BigDecimal after=b.cash().subtract(b.total());
                String memo=b.start()+" 至 "+b.end()+"，共 "+b.days().size()+" 天，日资产 × 年费率 ÷ "+b.end().lengthOfYear()+"，逐日累加后取分";
                var flow=ledger.createTransactionFlow(trace,a.getId(),a.getCustomerId(),a.getProductId(),"SERVICE_FEE",b.total().negate(),b.cash(),after,memo);
                flowId=flow.getId();
                BigDecimal avg=b.days().stream().map(Day::base).reduce(BigDecimal.ZERO,BigDecimal::add)
                        .divide(BigDecimal.valueOf(b.days().size()),6,RoundingMode.HALF_UP);
                ledger.recordClientFee(trace,a.getId(),a.getProductId(),flowId,avg,b.total(),b.rate(),"ADVISORY_FEE", "日均资产为计费基数，"+memo);
                a.setAvailableCash(after);
                a.setTotalAsset(a.getTotalAsset().subtract(b.total()));
                if(accounts.updateById(a)!=1) throw new BusinessException(409,"账户更新失败");
                ledger.createAssetSnapshot(a.getId());
            }
            int n=db.update("""
                UPDATE trade_advice_accrual SET charged_at=NOW(),charged_by=?,flow_id=?,charged=IF(fee_day=cycle_end,?,0)
                WHERE account_id=? AND fee_day BETWEEN ? AND ? AND cycle_end=? AND charged_at IS NULL
                """,actor.id(),flowId,b.total(),a.getId(),b.start(),b.end(),b.end());
            if(n!=b.days().size()) throw new BusinessException(409,"计费期间不完整，已撤回本次扣收");
        }
        return calculate(r,a);
    }
}
