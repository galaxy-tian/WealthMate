package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.unified.flow.NavFactorCalculator;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.annotation.Isolation;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import static com.example.advisor.fund.controller.ResearchActivityController.check;

/** All dates and price series belong to their actual source. Imports are atomic. */
@RestController
@RequestMapping("/api/research-activity")
@ConditionalOnProperty(name="advisor.unified",havingValue="true")
public class ResearchDataController {
    private final JdbcTemplate db;
    private final AuthService auth;

    public ResearchDataController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    private long admin(String h){
        var user=auth.getUserInfo(h,null);
        if(user.getRoles().stream().noneMatch(Set.of("ADMIN","SUPER_ADMIN")::contains))
            throw new BusinessException(403,"仅管理员可维护研究数据");
        return user.getUserId();
    }
    private void researcher(String h){
        if(!auth.getUserInfo(h,null).getRoles().contains("RESEARCHER"))throw new BusinessException(403,"仅研究员可查看");
    }

    @GetMapping("/data")
    @Transactional(readOnly=true)
    public ApiResponse<Map<String,Object>> data(@RequestHeader("Authorization") String h){
        researcher(h);
        Map<String,Object> result=new HashMap<>();
        result.put("indices",db.queryForList("""
            SELECT q.index_code code,q.index_name name,q.quote_day AS `day`,q.close_point pointValue,q.turnover_yi turnover,b.source_name sourceName
            FROM (SELECT *,ROW_NUMBER() OVER (PARTITION BY index_code ORDER BY quote_day DESC) rn FROM ua_index_quote) q
            JOIN ua_research_batch b ON b.batch_no=q.batch_no WHERE q.rn<=253 ORDER BY q.index_code,q.quote_day
            """));
        result.put("factorDate",db.queryForObject("""
            SELECT MAX((SELECT v.value_date FROM ua_factor_value v
                        WHERE v.factor_id=f.id AND v.target_type='FUND'
                        AND EXISTS(SELECT 1 FROM ua_fund u WHERE u.id=v.target_id AND u.status=1)
                        ORDER BY v.value_date DESC LIMIT 1))
            FROM ua_factor f WHERE f.status='ACTIVE' AND f.target_type='FUND'
            """,String.class));
        result.put("navDate",db.queryForObject("SELECT MAX(n.nav_date) FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id AND f.status=1",String.class));
        result.put("factorBatch",db.queryForObject("SELECT (SELECT batch_no FROM ua_factor_run WHERE state='SUCCESS' ORDER BY finished_at DESC,batch_no DESC LIMIT 1)",String.class));
        result.put("batch",db.queryForList("SELECT batch_no batchNo,source_name sourceName,from_day firstDay,to_day lastDay FROM ua_research_batch WHERE kind='NAV' ORDER BY id DESC LIMIT 1"));
        return ApiResponse.ok(result);
    }

    @GetMapping("/disclosures/{fund}")
    @Transactional(readOnly=true)
    public ApiResponse<Map<String,Object>> disclosures(@RequestHeader("Authorization") String h,@PathVariable("fund") long id){
        researcher(h);
        return ApiResponse.ok(Map.of(
            "holdings",db.queryForList("""
                SELECT report_date AS `date`,holding_name name,holding_code code,holding_type AS `type`,market_value AS `value`,ratio
                FROM fund_holding WHERE fund_id=? ORDER BY report_date DESC,ratio DESC
                """,id),
            "industries",db.queryForList("""
                SELECT report_date AS `date`,industry_name name,ratio FROM fund_industry_allocation
                WHERE fund_id=? ORDER BY report_date DESC,ratio DESC
                """,id),
            "announcements",db.queryForList("""
                SELECT publish_date AS `date`,title,content FROM fund_announcement
                WHERE fund_id=? AND status='ACTIVE' ORDER BY publish_date DESC,id DESC
                """,id)));
    }

    public record Batch(String kind,String source,List<List<String>> rows){}
    private static String text(String value,int max){
        check(value!=null && !value.isBlank() && value.trim().length()<=max,"字段为空或长度超限");
        return value.trim();
    }
    private static BigDecimal number(String value,int scale,int integerDigits){
        var n=new BigDecimal(text(value,30));
        check(n.scale()<=scale && n.precision()-n.scale()<=integerDigits,"数值精度或长度超出允许范围");
        return n;
    }
    private static BigDecimal percentage(String value){
        var n=number(value,6,4);
        check(n.signum()>=0 && n.compareTo(BigDecimal.valueOf(100))<=0,"百分比须在 0–100 之间");
        return n;
    }

    // Older imports recorded their date range but no fund list. On upgrade, repair that range
    // once for all funds with observations there. Subsequent imports keep an exact fund/day set.
    @EventListener(ApplicationReadyEvent.class)
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void repairBeforeAutoSync(){
        NavFactorCalculator.lock(db);
        var engine=new NavFactorCalculator(db);
        for(var prior:db.queryForList("""
            SELECT b.batch_no,b.user_id,b.from_day,b.to_day FROM ua_research_batch b
            WHERE b.kind='NAV' AND NOT EXISTS
              (SELECT 1 FROM ua_factor_run r WHERE r.batch_no=CONCAT('SYNC-',b.batch_no) AND r.state='SUCCESS')
            ORDER BY b.id
            """)){
            Map<Long,Set<LocalDate>> dirty=new TreeMap<>();
            db.query("SELECT fund_id,nav_date FROM ua_nav WHERE nav_date BETWEEN ? AND ?",
                    rs->{dirty.computeIfAbsent(rs.getLong(1),k->new HashSet<>()).add(rs.getDate(2).toLocalDate());},
                    prior.get("from_day"),prior.get("to_day"));
            String batch=prior.get("batch_no").toString();
            engine.rebuild("SYNC-"+batch,((Number)prior.get("user_id")).longValue(),batch,dirty);
        }
    }

    @PostMapping("/import")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ApiResponse<Map<String,Object>> upload(@RequestHeader("Authorization") String h,@RequestBody Batch batch){
        long actor=admin(h);
        String kind=text(batch.kind(),20),source=text(batch.source(),120);
        var rows=batch.rows();
        check(rows!=null && !rows.isEmpty() && rows.size()<=2000,"每次请导入 1 至 2000 行");
        int size= switch(kind){
            case "NAV","INDUSTRY","ANNOUNCEMENT" -> 4;
            case "INDEX" -> 5;
            case "HOLDING" -> 7;
            default -> throw new BusinessException(400,"未知数据类型");
        };
        var batchNo="RD-"+UUID.randomUUID();
        var seen=new HashSet<String>();
        var grouped=new HashSet<String>();
        var totals=new HashMap<String,BigDecimal>();
        LocalDate start=null,end=null;
        int line=0;
        Map<String,Long> funds=new HashMap<>();
        Map<Long,Set<LocalDate>> dirty=new TreeMap<>();
        if(kind.equals("NAV"))NavFactorCalculator.lock(db);
        // Serialize uploads against the same funds, including replacement of complete holdings by report date.
        if(!kind.equals("INDEX"))db.query("SELECT fund_code,id FROM ua_fund WHERE status=1 ORDER BY id FOR UPDATE",
                rs->{funds.put(rs.getString(1),rs.getLong(2));});
        for(var r:rows){
            line++;
            try{
                check(r!=null && r.size()==size,"列数应为 "+size);
                String code=text(r.get(0),24);
                LocalDate day=LocalDate.parse(text(r.get(1),10));
                if(start==null || day.isBefore(start))start=day;
                if(end==null || day.isAfter(end))end=day;
                String group=code+"@"+day;
                Long fund=funds.get(code);
                check(fund!=null || kind.equals("INDEX"),"未找到启用的基金 "+code);
                String key=Set.of("NAV","INDEX").contains(kind)?group:group+"@"+r.get(2).trim();
                check(seen.add(key),"该日期存在重复记录");
                switch(kind){
                    case "NAV" -> {
                        var nav=number(r.get(2),8,12);
                        var growth=number(r.get(3),6,8);
                        check(nav.signum()>0&&growth.compareTo(BigDecimal.valueOf(-100))>0,"净值必须为正，日涨幅须大于 -100%");
                        db.update("""
                            INSERT INTO ua_nav(fund_id,nav_date,nav,daily_growth_rate) VALUES(?,?,?,?)
                            ON DUPLICATE KEY UPDATE nav=VALUES(nav),daily_growth_rate=VALUES(daily_growth_rate)
                            """,fund,day,nav,growth);
                        dirty.computeIfAbsent(fund,k->new HashSet<>()).add(day);
                    }
                    case "INDEX" -> {
                        BigDecimal close=number(r.get(3),6,14), turnover=number(r.get(4),6,14);
                        check(close.signum()>0 && turnover.signum()>=0 && code.matches("[A-Za-z0-9._-]+"),"请检查指数代码、收盘点位和成交额");
                        db.update("""
                            INSERT INTO ua_index_quote(index_code,quote_day,index_name,close_point,turnover_yi,batch_no) VALUES(?,?,?,?,?,?)
                            ON DUPLICATE KEY UPDATE index_name=VALUES(index_name),close_point=VALUES(close_point),turnover_yi=VALUES(turnover_yi),batch_no=VALUES(batch_no)
                            """,code,day,text(r.get(2),60),close,turnover,batchNo);
                    }
                    case "HOLDING","INDUSTRY" -> {
                        boolean holding="HOLDING".equals(kind);
                        var ratio=percentage(r.get(holding?5:3));
                        check(totals.merge(group,ratio,BigDecimal::add).compareTo(BigDecimal.valueOf(100))<=0,"同日占比合计超过 100%");
                        if(grouped.add(group))db.update(holding?"DELETE FROM fund_holding WHERE fund_id=? AND report_date=?":
                            "DELETE FROM fund_industry_allocation WHERE fund_id=? AND report_date=?",fund,day);
                        if(holding){
                            BigDecimal amount=number(r.get(6),6,14);
                            check(amount.signum()>=0,"市值不能为负");
                            db.update("INSERT INTO fund_holding(fund_id,report_date,holding_code,holding_name,holding_type,ratio,market_value) VALUES(?,?,?,?,?,?,?)",
                                    fund,day,text(r.get(2),64),text(r.get(3),128),text(r.get(4),64),ratio,amount);
                        }else db.update("INSERT INTO fund_industry_allocation(fund_id,report_date,industry_name,ratio) VALUES(?,?,?,?)",
                                fund,day,text(r.get(2),128),ratio);
                    }
                    case "ANNOUNCEMENT" -> {
                        String title=text(r.get(2),255),content=text(r.get(3),10000);
                        if(db.queryForObject("SELECT COUNT(*) FROM fund_announcement WHERE fund_id=? AND publish_date=? AND title=?",Integer.class,fund,day,title)>0)
                            db.update("UPDATE fund_announcement SET content=? WHERE fund_id=? AND publish_date=? AND title=?",content,fund,day,title);
                        else db.update("INSERT INTO fund_announcement(fund_id,publish_date,title,content) VALUES(?,?,?,?)",fund,day,title,content);
                    }
                }
            }catch(BusinessException ex){throw new BusinessException(400,"数据第 "+line+" 行，"+ex.getMessage());}
            catch(DateTimeParseException | NumberFormatException | NullPointerException ex){throw new BusinessException(400,"数据第 "+line+" 行，日期或数值无效");}
        }
        db.update("INSERT INTO ua_research_batch(batch_no,kind,user_id,from_day,to_day,row_count,source_name) VALUES(?,?,?,?,?,?,?)",
                batchNo,kind,actor,start,end,rows.size(),source);
        if(kind.equals("NAV")){
            String factorBatch="SYNC-"+batchNo;
            int count=new NavFactorCalculator(db).rebuild(factorBatch,actor,batchNo,dirty);
            return ApiResponse.ok(Map.of("batchNo",batchNo,"rowCount",rows.size(),"factorBatch",factorBatch,"factorObservations",count));
        }
        return ApiResponse.ok(Map.of("batchNo",batchNo,"rowCount",rows.size()));
    }
}
