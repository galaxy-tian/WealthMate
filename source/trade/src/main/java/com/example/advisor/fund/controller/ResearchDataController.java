package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.unified.flow.NavFactorCalculator;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.annotation.Isolation;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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
        var request=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(request!=null)request.setAttribute("operator",
            new com.example.advisor.auth.service.impl.WorkspaceAccess.Actor(user.getUserId(),user.getUsername()),0);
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

    public record Batch(String kind,String source,List<List<String>> rows,String token){}
    public record Decision(int line,String action,String message){}
    public record Preview(String token,int added,int updated,int replaced,int errors,List<Decision> rows){}
    private record Group(String target,LocalDate day){}
    private record Entry(int line, String code, Long fund, Group group, List<String> cells){}
    private record Plan(String kind,String source,List<Entry> entries,Preview preview){}

    // Failed writes have no committed research batch. Surface only the audit
    // classification here, without exposing request content or driver diagnostics.
    @GetMapping("/import/rejections")
    @Transactional(readOnly=true)
    public ApiResponse<List<Map<String,Object>>> rejections(@RequestHeader("Authorization") String h){
        admin(h);
        return ApiResponse.ok(db.queryForList("""
            SELECT l.id,DATE_FORMAT(l.created_at,'%Y-%m-%d %H:%i:%s') AS createdAt,
                   COALESCE(u.username,'—') AS `operator`,
                   CASE l.request_uri WHEN '/api/fund-admin/import' THEN '档案写入'
                     WHEN '/api/fund-admin/status' THEN '档案启停' ELSE '研究数据写入' END AS actionName,
                   CASE WHEN l.error_message LIKE '%409' THEN '预览或档案已失效，请刷新后重试'
                     WHEN l.error_message LIKE '%403' THEN '权限不足'
                     WHEN l.error_message LIKE '%400' THEN '业务校验未通过，请重新核对数据和引用关系'
                     ELSE '未完成写入，请核对系统操作日志' END AS reason
              FROM sys_operation_log l LEFT JOIN ua_user u ON u.id=l.user_id
             WHERE l.request_method='POST' AND l.result='FAIL'
               AND l.request_uri IN ('/api/fund-admin/import','/api/fund-admin/status','/api/research-activity/import')
             ORDER BY l.id DESC LIMIT 100
            """));
    }

    @GetMapping("/import/batches")
    @Transactional(readOnly=true)
    public ApiResponse<List<Map<String,Object>>> batches(@RequestHeader("Authorization") String h){
        admin(h);
        return ApiResponse.ok(db.queryForList("""
            SELECT b.batch_no AS batchNo,b.kind AS kind,b.source_name AS `source`,u.username AS `operator`,
                   DATE_FORMAT(b.from_day,'%Y-%m-%d') AS fromDay,DATE_FORMAT(b.to_day,'%Y-%m-%d') AS toDay,
                   b.row_count AS rowCount,DATE_FORMAT(b.created_at,'%Y-%m-%d %H:%i:%s') AS createdAt,
                   r.batch_no AS factorBatch,r.state AS factorState
              FROM ua_research_batch b JOIN ua_user u ON u.id=b.user_id
              LEFT JOIN ua_factor_run r ON b.kind='NAV' AND r.batch_no=CONCAT('SYNC-',b.batch_no)
             ORDER BY b.id DESC LIMIT 500
            """));
    }

    private static String text(String value,int max,String field){
        check(value!=null && !value.isBlank(),field+"不能为空");
        check(value.trim().length()<=max,field+"不能超过 "+max+" 个字符");
        return value.trim();
    }
    private static BigDecimal number(String value,int scale,int integerDigits,String field){
        BigDecimal n;
        try{n=new BigDecimal(text(value,30,field));}
        catch(NumberFormatException ex){throw new BusinessException(400,field+"须为数值，不带单位和百分号");}
        check(n.scale()<=scale && (long)n.precision()-n.scale()<=integerDigits,field+"最多 "+integerDigits+" 位整数、"+scale+" 位小数");
        return n;
    }

    private static Entry parse(int line, List<String> raw, int size, String kind, Map<String,Long> funds){
        check(raw!=null && raw.size()==size,"列数应为 "+size);
        var r=raw.stream().map(s->s==null?"":s.trim()).toList();
        boolean index=kind.equals("INDEX");
        String code=text(r.get(0),24,index?"指数代码":"基金代码");
        Long fund=funds.get(code);
        if(!index){
            check(code.matches("[0-9]{6}"),"基金代码应为 6 位数字，请保留前导零");
            check(fund!=null,"未找到启用的基金 "+code);
        }
        LocalDate day;
        try{day=LocalDate.parse(r.get(1));}
        catch(DateTimeParseException ex){throw new BusinessException(400,"日期应为有效的 YYYY-MM-DD");}
        check(day.getYear()>=1000&&day.getYear()<=9999,"日期超出范围");
        switch(kind){
            case "NAV" -> {
                check(number(r.get(2),8,12,"单位净值").signum()>0,"单位净值必须为正");
                check(number(r.get(3),6,8,"日涨幅").compareTo(BigDecimal.valueOf(-100))>0,"日涨幅须大于 -100%");
            }
            case "INDEX" -> {
                check(code.matches("[A-Za-z0-9._-]+"),"请检查指数代码");
                text(r.get(2),60,"指数名称");
                check(number(r.get(3),6,14,"收盘点位").signum()>0,"收盘点位必须为正");
                check(number(r.get(4),6,14,"成交额").signum()>=0,"成交额不能为负");
            }
            case "HOLDING","INDUSTRY" -> {
                boolean holding=kind.equals("HOLDING");
                if(holding){
                    text(r.get(2),64,"证券代码");
                    text(r.get(3),128,"证券名称");
                    text(r.get(4),64,"证券类型");
                    check(number(r.get(6),6,14,"持仓市值").signum()>=0,"市值不能为负");
                }else text(r.get(2),128,"行业名称");
                var ratio=number(r.get(holding?5:3),6,4,"占比");
                check(ratio.signum()>=0 && ratio.compareTo(BigDecimal.valueOf(100))<=0,"占比须在 0–100 之间");
            }
            case "ANNOUNCEMENT" -> {
                text(r.get(2),255,"公告标题");
                text(r.get(3),10000,"公告正文");
            }
        }
        return new Entry(line,code,fund,new Group(index?code.toUpperCase(Locale.ROOT):fund.toString(),day),r);
    }

    // One query per chunk, even for a full 2,000-line NAV preview. For holdings and
    // industries the unit of replacement is a whole fund/report, not a single security.
    private Map<Group,List<String>> current(String kind, Collection<Group> groups, boolean write, MessageDigest digest){
        var sql=switch(kind){
            case "NAV" -> "SELECT fund_id,nav_date,'',JSON_ARRAY(nav,daily_growth_rate) FROM ua_nav WHERE (fund_id,nav_date)";
            case "INDEX" -> "SELECT index_code,quote_day,'',JSON_ARRAY(index_name,close_point,turnover_yi,batch_no) FROM ua_index_quote WHERE (index_code,quote_day)";
            case "HOLDING" -> "SELECT fund_id,report_date,holding_code,JSON_ARRAY(id,holding_name,holding_type,ratio,market_value) FROM fund_holding WHERE (fund_id,report_date)";
            case "INDUSTRY" -> "SELECT fund_id,report_date,industry_name,JSON_ARRAY(id,ratio) FROM fund_industry_allocation WHERE (fund_id,report_date)";
            case "ANNOUNCEMENT" -> "SELECT fund_id,publish_date,title,JSON_ARRAY(id,content,status) FROM fund_announcement WHERE (fund_id,publish_date)";
            default -> throw new IllegalArgumentException(kind);
        };
        var list=List.copyOf(groups);
        Map<Group,List<String>> found=new HashMap<>();
        boolean byCode=kind.equals("INDEX");
        for(int i=0;i<list.size();i+=250){
            var chunk=list.subList(i,Math.min(i+250,list.size()));
            var args=new ArrayList<>();
            for(var pair:chunk){
                args.add(byCode?pair.target:Long.valueOf(pair.target));
                args.add(pair.day);
            }
            String in=String.join(",",Collections.nCopies(chunk.size(),"(?,?)"));
            String order=byCode?" ORDER BY index_code,quote_day":" ORDER BY id";
            db.query(sql+" IN ("+in+")"+order+(write?" FOR UPDATE":""),rs->{
                String target=rs.getString(1).toUpperCase(Locale.ROOT);
                var group=new Group(target,rs.getDate(2).toLocalDate());
                String label=Objects.toString(rs.getString(3),"");
                found.computeIfAbsent(group,k->new ArrayList<>()).add(label.toUpperCase(Locale.ROOT));
                stamp(digest,target,group.day.toString(),label,rs.getString(4));
            },args.toArray());
        }
        return found;
    }
    private static void stamp(MessageDigest digest, String... fields){
        for(String field:fields){
            byte[] bytes=field.getBytes(StandardCharsets.UTF_8);
            digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());
            digest.update(bytes);
        }
    }

    private Plan plan(Batch batch,long actor,boolean write){
        String kind=text(batch.kind(),20,"数据类型"),source=text(batch.source(),120,"来源");
        var rows=batch.rows();
        check(rows!=null && !rows.isEmpty() && rows.size()<=2000,"每次请导入 1 至 2000 行");
        int size=switch(kind){
            case "NAV","INDUSTRY","ANNOUNCEMENT" -> 4;
            case "INDEX" -> 5;
            case "HOLDING" -> 7;
            default -> throw new BusinessException(400,"未知数据类型");
        };

        // Match the existing NAV lock order. Index uploads have no fund rows to
        // lock for a new code, so they also take the shared market-write guard.
        if(write && (kind.equals("NAV")||kind.equals("INDEX")))NavFactorCalculator.lock(db);
        Map<String,Long> funds=new HashMap<>();
        if(!kind.equals("INDEX"))db.query("SELECT fund_code,id FROM ua_fund WHERE status=1 ORDER BY id"+(write?" FOR UPDATE":""),
                rs->{funds.put(rs.getString(1),rs.getLong(2));});
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
        stamp(digest,Long.toString(actor),kind,source,Integer.toString(rows.size()));
        List<Entry> entries=new ArrayList<>();
        Map<Group,Map<String,Integer>> seen=new LinkedHashMap<>();
        Map<Group,BigDecimal> totals=new HashMap<>();
        var decisions=new Decision[rows.size()];
        boolean replace=kind.equals("HOLDING")||kind.equals("INDUSTRY");
        boolean announcement=kind.equals("ANNOUNCEMENT");
        for(int i=0;i<rows.size();i++){
            try{
                Entry e=parse(i+1,rows.get(i),size,kind,funds);
                var r=e.cells;
                String key=replace||announcement?r.get(2).toUpperCase(Locale.ROOT):"";
                Integer first=seen.computeIfAbsent(e.group,k->new HashMap<>()).putIfAbsent(key,i+1);
                check(first==null,"与第 "+first+" 行重复，同一日期的同一条记录只能出现一次");
                if(replace){
                    var total=totals.merge(e.group,new BigDecimal(r.get(kind.equals("HOLDING")?5:3)),BigDecimal::add);
                    check(total.compareTo(BigDecimal.valueOf(100))<=0,"同一基金同一报告日的占比合计超过 100%");
                }
                entries.add(e);
                stamp(digest,e.group.target);
                stamp(digest,r.toArray(String[]::new));
            }catch(BusinessException ex){
                decisions[i]=new Decision(i+1,"ERROR",ex.getMessage());
            }
        }
        var current=current(kind,seen.keySet(),write,digest);
        int added=0,updated=0;
        for(var entry:entries){
            var old=current.getOrDefault(entry.group,List.of());
            boolean exists=announcement?old.contains(entry.cells.get(2).toUpperCase(Locale.ROOT)):!old.isEmpty();
            if(exists)updated++;else added++;
            String action=!exists?"ADD":replace?"REPLACE":"UPDATE";
            String message=!exists?"新增记录":replace?"整期替换原有 "+old.size()+" 条明细":"更新已有记录";
            decisions[entry.line-1]=new Decision(entry.line,action,message);
        }
        int replaced=replace?current.values().stream().mapToInt(List::size).sum():0;
        int errors=rows.size()-entries.size();
        String token=errors==0?HexFormat.of().formatHex(digest.digest()):"";
        return new Plan(kind,source,entries,new Preview(token,added,updated,replaced,errors,List.of(decisions)));
    }

    @PostMapping("/import/preview")
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public ApiResponse<Preview> preview(@RequestHeader("Authorization") String h,@RequestBody Batch batch){
        return ApiResponse.ok(plan(batch,admin(h),false).preview);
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
        var plan=plan(batch,actor,true);
        var preview=plan.preview;
        if(preview.errors>0){
            var first=preview.rows.stream().filter(d->d.action.equals("ERROR")).findFirst().orElseThrow();
            throw new BusinessException(400,"数据第 "+first.line+" 行，"+first.message);
        }
        // Older scripts did not send a token. Clients using preview must confirm
        // exactly the inspected input and the same stored records, under lock.
        if(batch.token()!=null&&!batch.token().equals(preview.token))
            throw new BusinessException(409,"文件、来源或原有数据已变化，请重新预览后确认");
        var batchNo="RD-"+UUID.randomUUID();
        var grouped=new HashSet<Group>();
        LocalDate start=null,end=null;
        Map<Long,Set<LocalDate>> dirty=new TreeMap<>();
        for(Entry entry:plan.entries){
            var r=entry.cells;
            LocalDate day=entry.group.day;
            Long fund=entry.fund;
            if(start==null || day.isBefore(start))start=day;
            if(end==null || day.isAfter(end))end=day;
            switch(plan.kind){
                case "NAV" -> {
                    db.update("""
                        INSERT INTO ua_nav(fund_id,nav_date,nav,daily_growth_rate) VALUES(?,?,?,?)
                        ON DUPLICATE KEY UPDATE nav=VALUES(nav),daily_growth_rate=VALUES(daily_growth_rate)
                        """,fund,day,new BigDecimal(r.get(2)),new BigDecimal(r.get(3)));
                    dirty.computeIfAbsent(fund,k->new HashSet<>()).add(day);
                }
                case "INDEX" -> db.update("""
                        INSERT INTO ua_index_quote(index_code,quote_day,index_name,close_point,turnover_yi,batch_no) VALUES(?,?,?,?,?,?)
                        ON DUPLICATE KEY UPDATE index_name=VALUES(index_name),close_point=VALUES(close_point),turnover_yi=VALUES(turnover_yi),batch_no=VALUES(batch_no)
                        """,entry.code,day,r.get(2),new BigDecimal(r.get(3)),new BigDecimal(r.get(4)),batchNo);
                case "HOLDING","INDUSTRY" -> {
                    boolean holding="HOLDING".equals(plan.kind);
                    if(grouped.add(entry.group))db.update(holding?"DELETE FROM fund_holding WHERE fund_id=? AND report_date=?":
                        "DELETE FROM fund_industry_allocation WHERE fund_id=? AND report_date=?",fund,day);
                    if(holding){
                        db.update("INSERT INTO fund_holding(fund_id,report_date,holding_code,holding_name,holding_type,ratio,market_value) VALUES(?,?,?,?,?,?,?)",
                            fund,day,r.get(2),r.get(3),r.get(4),new BigDecimal(r.get(5)),new BigDecimal(r.get(6)));
                    }else db.update("INSERT INTO fund_industry_allocation(fund_id,report_date,industry_name,ratio) VALUES(?,?,?,?)",
                            fund,day,r.get(2),new BigDecimal(r.get(3)));
                }
                case "ANNOUNCEMENT" -> {
                    String title=r.get(2),content=r.get(3);
                    if(preview.rows.get(entry.line-1).action.equals("UPDATE"))
                        db.update("UPDATE fund_announcement SET content=? WHERE fund_id=? AND publish_date=? AND title=?",content,fund,day,title);
                    else db.update("INSERT INTO fund_announcement(fund_id,publish_date,title,content) VALUES(?,?,?,?)",fund,day,title,content);
                }
            }
        }
        db.update("INSERT INTO ua_research_batch(batch_no,kind,user_id,from_day,to_day,row_count,source_name) VALUES(?,?,?,?,?,?,?)",
                batchNo,plan.kind,actor,start,end,plan.entries.size(),plan.source);
        if(plan.kind.equals("NAV")){
            String factorBatch="SYNC-"+batchNo;
            int count=new NavFactorCalculator(db).rebuild(factorBatch,actor,batchNo,dirty);
            return ApiResponse.ok(Map.of("batchNo",batchNo,"rowCount",plan.entries.size(),"factorBatch",factorBatch,"factorObservations",count));
        }
        return ApiResponse.ok(Map.of("batchNo",batchNo,"rowCount",plan.entries.size()));
    }
}
