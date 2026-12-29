package com.example.advisor.portfolio.controller;

import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.service.impl.TradeCalendar;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/operation/products/{id}/rules")
@RequiredArgsConstructor
public class RuleRevisionController {
    private final JdbcTemplate db;
    private final TradeCalendar calendar;
    private final ObjectMapper json;
    public record Band(long fundId,String direction,int minDays,BigDecimal rate) {}
    public record Rule(BigDecimal buyFeeRate, BigDecimal redeemFeeRate, BigDecimal advisoryFeeRate,
                       BigDecimal minBuyAmount, BigDecimal minAppendAmount, BigDecimal minRedeemAmount,
                       Integer lockPeriodDays,Integer buyConfirmDays,Integer redeemConfirmDays,Integer cycleMonths,
                       String feeRule,String redeemRule,List<Band> tariffs) {}
    public record Change(Integer revision, Rule rule) {}
    private static void check(boolean ok, String msg){ if(!ok) throw new BusinessException(409,msg); }
    private static void validRate(BigDecimal v) {
        check(v!=null && v.signum()>=0 && v.compareTo(BigDecimal.ONE)<=0 && v.stripTrailingZeros().scale()<=6,"请填写 0 至 100% 之间的费率，最多四位百分比小数");
    }
    private void validate(long id,Rule r){
        check(r!=null,"缺少规则内容");
        validRate(r.buyFeeRate); validRate(r.redeemFeeRate); validRate(r.advisoryFeeRate);
        for(BigDecimal v:Arrays.asList(r.minBuyAmount,r.minAppendAmount,r.minRedeemAmount))
            check(v!=null && v.signum()>=0,"最低金额未填写或为负数");
        check(r.lockPeriodDays!=null && r.lockPeriodDays>=0,"请核对锁定天数");
        for(Integer d:Arrays.asList(r.buyConfirmDays,r.redeemConfirmDays))
            check(d!=null && d>=0 && d<=60,"请核对确认天数");
        check(r.cycleMonths!=null && Set.of(1,3).contains(r.cycleMonths),"投顾计提周期仅支持月、季");
        check(r.tariffs!=null,"缺少成分费用设置");
        Set<String> keys=new HashSet<>();
        for(Band b:r.tariffs) {
            validRate(b.rate);
            check(b.minDays>=0 && ("SELL".equals(b.direction) || ("BUY".equals(b.direction) && b.minDays==0)),"请核对阶梯方向和持有天数");
            check(keys.add(b.fundId+"/"+b.direction+"/"+b.minDays),"成分费率档位重复");
            check(Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM portfolio_holding WHERE product_id=? AND fund_id=?)",Boolean.class,id,b.fundId)),"费率标的不是当前产品的成分");
        }
        for(Band b:r.tariffs) check(keys.contains(b.fundId+"/"+b.direction+"/0"),"阶梯费用需提供 0 天基础档");
    }
    private List<Map<String,Object>> history(long id) {
        return db.queryForList("""
          SELECT r.revision,r.status,CAST(r.payload AS CHAR) AS payload,r.updated_at AS updated,
            coalesce(u.display_name,u.username) AS author,coalesce(a.display_name,a.username) AS reviewer
          FROM wm_rule_version r JOIN ua_user u ON u.id=r.created_by LEFT JOIN ua_user a ON a.id=r.approved_by
          WHERE r.product_id=? ORDER BY revision DESC
          """,id);
    }
    private Rule active(long id){
        var bands=db.query("SELECT fund_id,direction,min_days,rate FROM trade_fund_tariff WHERE product_id=? ORDER BY fund_id,direction,min_days",
            (s,n)->new Band(s.getLong(1),s.getString(2),s.getInt(3),s.getBigDecimal(4)),id);
        return db.query("""
          SELECT r.*,COALESCE(p.cycle_months,1) AS cycle FROM portfolio_product_rule r LEFT JOIN trade_fee_policy p ON r.product_id=p.product_id
          WHERE r.product_id=? AND r.status='ACTIVE'
          """,(s,n)->new Rule(s.getBigDecimal("buy_fee_rate"),s.getBigDecimal("redeem_fee_rate"),s.getBigDecimal("advisory_fee_rate"),
          s.getBigDecimal("min_buy_amount"),s.getBigDecimal("min_append_amount"),s.getBigDecimal("min_redeem_amount"),
          s.getInt("lock_period_days"),s.getInt("buy_confirm_days"),s.getInt("redeem_confirm_days"),s.getInt("cycle"),
          s.getString("fee_rule"),s.getString("redeem_rule"),bands),id).stream().findFirst().orElse(null);
    }
    @GetMapping public ApiResponse<?> read(@PathVariable long id) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("active",active(id));result.put("versions",history(id));
        result.put("funds",db.queryForList("SELECT h.fund_id id,f.fund_name name FROM portfolio_holding h JOIN ua_fund f ON f.id=h.fund_id WHERE h.product_id=?",id));
        return ApiResponse.ok(result);
    }
    @PostMapping("/{action}") @Transactional(rollbackFor=Exception.class)
    public ApiResponse<?> change(@PathVariable long id,@PathVariable String action,@RequestBody Change input) throws Exception {
        var user=WorkspaceAccess.requireOperator();
        check(!db.queryForList("SELECT id FROM portfolio_product WHERE id=? FOR UPDATE",id).isEmpty(),"产品不存在");
        var last=db.queryForList("SELECT * FROM wm_rule_version WHERE product_id=? ORDER BY revision DESC LIMIT 1 FOR UPDATE",id);
        var row=last.isEmpty()?Map.<String,Object>of():last.get(0);
        int rev=((Number)row.getOrDefault("revision",0)).intValue();
        check(Objects.equals(input.revision,rev),"规则版本已变化，请刷新");
        String state=String.valueOf(row.get("status"));
        if("draft".equals(action)){
            validate(id,input.rule);
            check(!"PENDING".equals(state),"待审版本不能覆盖，请先完成复核");
            if("DRAFT".equals(state))db.update("UPDATE wm_rule_version SET status='SUPERSEDED' WHERE product_id=? AND revision=?",id,rev);
            if(rev==0 && active(id)!=null)db.update("INSERT INTO wm_rule_version(product_id,revision,status,payload,created_by) VALUES (?,0,'ACTIVE',?,?)",id,json.writeValueAsString(active(id)),user.id());
            db.update("INSERT INTO wm_rule_version(product_id,revision,status,payload,created_by) VALUES (?,?,'DRAFT',?,?)",id,rev+1,json.writeValueAsString(input.rule),user.id());
        } else if("submit".equals(action)){
            check("DRAFT".equals(state),"请先保存草稿");
            check(((Number)row.get("created_by")).longValue()==user.id(),"仅草稿维护人可以提交");
            db.update("UPDATE wm_rule_version SET status='PENDING' WHERE product_id=? AND revision=?",id,rev);
        } else {
            WorkspaceAccess.requireReviewer();
            check("PENDING".equals(state),"请先提交审核");
            check(((Number)row.get("created_by")).longValue()!=user.id(),"不能复核自己提交的规则");
            check("publish".equals(action)||"reject".equals(action),"无效的审核操作");
            if("publish".equals(action)){
                var r=json.readValue(row.get("payload").toString(),Rule.class);
                validate(id,r);
                apply(id,r);
                db.update("UPDATE wm_rule_version SET status='ARCHIVED' WHERE product_id=? AND status='ACTIVE'",id);
            }
            db.update("UPDATE wm_rule_version SET status=?,approved_by=? WHERE product_id=? AND revision=?","publish".equals(action)?"ACTIVE":"REJECTED",user.id(),id,rev);
        }
        return read(id);
    }
    private void apply(long id,Rule r){
        db.update("""
          INSERT INTO portfolio_product_rule(product_id,min_buy_amount,min_append_amount,min_additional_amount,min_redeem_amount,
            lock_period_days,buy_fee_rate,redeem_fee_rate,advisory_fee_rate,buy_confirm_days,redeem_confirm_days,fee_rule,redeem_rule,status)
          VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,'ACTIVE') ON DUPLICATE KEY UPDATE min_buy_amount=VALUES(min_buy_amount),
            min_append_amount=VALUES(min_append_amount),min_additional_amount=VALUES(min_additional_amount),min_redeem_amount=VALUES(min_redeem_amount),
            lock_period_days=VALUES(lock_period_days),buy_fee_rate=VALUES(buy_fee_rate),redeem_fee_rate=VALUES(redeem_fee_rate),
            advisory_fee_rate=VALUES(advisory_fee_rate),buy_confirm_days=VALUES(buy_confirm_days),redeem_confirm_days=VALUES(redeem_confirm_days),
            fee_rule=VALUES(fee_rule),redeem_rule=VALUES(redeem_rule),status='ACTIVE'
          """,id,r.minBuyAmount,r.minAppendAmount,r.minAppendAmount,r.minRedeemAmount,r.lockPeriodDays,
          r.buyFeeRate,r.redeemFeeRate,r.advisoryFeeRate,r.buyConfirmDays,r.redeemConfirmDays,r.feeRule,r.redeemRule);
        db.update("""
            INSERT INTO trade_fee_policy(product_id,cycle_months,effective_from,annual_rate) VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE cycle_months=VALUES(cycle_months),effective_from=VALUES(effective_from),annual_rate=VALUES(annual_rate)
            """,id,r.cycleMonths,calendar.instructionTime().toLocalDate(),r.advisoryFeeRate);
        db.update("DELETE FROM trade_fund_tariff WHERE product_id=?",id);
        for(Band b:r.tariffs)db.update("INSERT INTO trade_fund_tariff(product_id,fund_id,direction,min_days,rate) VALUES(?,?,?,?,?)",id,b.fundId,b.direction,b.minDays,b.rate);
    }
}
