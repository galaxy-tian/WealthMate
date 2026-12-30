package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unified.flow.NavFactorCalculator;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Master-data changes use the same database, access rules and import journal as research data. */
@RestController
@RequestMapping("/api/fund-admin")
@ConditionalOnProperty(name="advisor.unified",havingValue="true")
public class FundAdminController {
    private final JdbcTemplate db;
    private final AuthService auth;
    private final ObjectMapper json;

    public FundAdminController(JdbcTemplate db,AuthService auth,ObjectMapper json){
        this.db=db;
        this.auth=auth;
        this.json=json;
    }
    private long admin(String header){
        var user=auth.getUserInfo(header,null);
        var request=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(request!=null)request.setAttribute("operator",
            new com.example.advisor.auth.service.impl.WorkspaceAccess.Actor(user.getUserId(),user.getUsername()),0);
        if(user.getRoles().stream().noneMatch(Set.of("ADMIN","SUPER_ADMIN")::contains))
            throw new BusinessException(403,"仅管理员可维护基金档案");
        return user.getUserId();
    }
    private static void require(boolean ok,String message){
        if(!ok)throw new BusinessException(400,message);
    }
    private String digest(Object data){
        try{
            byte[] bytes=json.writeValueAsBytes(data);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        }catch(JsonProcessingException|NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    private record Profile(String code,String name,String type,int risk,String company,
                           String full,String managers,String start,String bank,String bench,String scale,String scaleDate){}
    private record Entry(long id,Profile profile,int status,String version){}
    private static String value(String s){return s==null?"":s.strip();}
    private static String nullable(String s){return s.isEmpty()?null:s;}
    private Map<String,Entry> entries(){
        Map<Long,List<String>> managers=new HashMap<>();
        db.query("""
            SELECT l.fund_id,m.manager_name FROM ua_manager_link l JOIN ua_manager m ON m.id=l.manager_id
            WHERE l.current_flag=1 ORDER BY l.fund_id,l.id
            """,r->{managers.computeIfAbsent(r.getLong(1),k->new ArrayList<>()).add(r.getString(2));});
        Map<String,Entry> funds=new LinkedHashMap<>();
        db.query("""
            SELECT f.id,f.fund_code,f.fund_name,f.fund_type,f.risk_level,c.company_name,f.full_name,
                   f.inception_date,f.custodian,f.benchmark,f.aum_100m,f.aum_date,f.status,f.updated_at
            FROM ua_fund f JOIN ua_company c ON c.id=f.company_id ORDER BY f.fund_code
            """,r->{
            long id=r.getLong(1);
            var aum=r.getBigDecimal(11);
            var p=new Profile(r.getString(2),r.getString(3),r.getString(4),r.getInt(5),r.getString(6),
                    value(r.getString(7)),String.join("、",managers.getOrDefault(id,List.of())),value(r.getString(8)),
                    value(r.getString(9)),value(r.getString(10)),aum==null?"":aum.stripTrailingZeros().toPlainString(),
                    value(r.getString(12)));
            int status=r.getInt(13);
            funds.put(p.code,new Entry(id,p,status,digest(List.of(id,p,status,r.getString(14)))));
        });
        return funds;
    }

    private record Disclosure(int count,String date){}
    private Map<Long,Disclosure> disclosure(String sql){
        var result=new HashMap<Long,Disclosure>();
        db.query(sql,r->{result.put(r.getLong(1),new Disclosure(r.getInt(2),r.getString(3)));});
        return result;
    }
    private static final Disclosure NONE=new Disclosure(0,null);

    @GetMapping("/overview")
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public ApiResponse<?> overview(@RequestHeader("Authorization") String h){
        admin(h);
        var funds=entries();
        var companies=db.queryForList("SELECT company_name FROM ua_company WHERE status=1 ORDER BY company_name",String.class);
        var types=new TreeSet<String>();
        var dates=new HashMap<Long,Set<String>>();
        var values=new HashMap<Long,BigDecimal>();
        var latest=new HashMap<Long,String>();
        var moves=new HashMap<Long,String>();
        db.query("SELECT fund_id,nav_date,nav,daily_growth_rate FROM ua_nav ORDER BY fund_id,nav_date",r->{
            long id=r.getLong(1);
            String date=r.getString(2);
            latest.put(id,date);
            values.put(id,r.getBigDecimal(3));
            if(r.getBigDecimal(4)!=null&&r.getBigDecimal(4).abs().compareTo(BigDecimal.TEN)>=0)
                moves.put(id,date+"  "+r.getBigDecimal(4).stripTrailingZeros().toPlainString()+"%");
            if(r.getBigDecimal(4)!=null)dates.computeIfAbsent(id,k->new TreeSet<>()).add(date);
        });
        var enabled=funds.values().stream().filter(f->f.status==1).toList();
        String navDate=enabled.stream().map(f->latest.get(f.id)).filter(Objects::nonNull).max(String::compareTo).orElse(null);
        // Mirror WealthMateMarketController: longer histories have priority; ties use the immutable fund ID.
        List<Long> ranked=enabled.stream().map(Entry::id).sorted(Comparator
                .comparingInt((Long id)->dates.getOrDefault(id,Set.of()).size()).reversed().thenComparingLong(id->id)).toList();
        var eligible=new HashSet<Long>();
        var common=new TreeSet<String>();
        for(long id:ranked){
            var intersection=new TreeSet<>(dates.getOrDefault(id,Set.of()));
            if(!common.isEmpty())intersection.retainAll(common);
            if(intersection.size()>=252){eligible.add(id);common=intersection;}
        }
        var holdings=disclosure("SELECT fund_id,COUNT(*),MAX(report_date) FROM fund_holding GROUP BY fund_id");
        var industries=disclosure("SELECT fund_id,COUNT(*),MAX(report_date) FROM fund_industry_allocation GROUP BY fund_id");
        var notices=disclosure("SELECT fund_id,COUNT(*),MAX(publish_date) FROM fund_announcement WHERE status='ACTIVE' GROUP BY fund_id");
        List<Map<String,Object>> rows=new ArrayList<>();
        for(var e:funds.values()){
            long id=e.id;
            types.add(e.profile.type);
            Map<String,Object> row=json.convertValue(e.profile,new com.fasterxml.jackson.core.type.TypeReference<Map<String,Object>>(){});
            row.put("id",id);
            row.put("status",e.status);
            row.put("version",e.version);
            row.put("navDate",latest.get(id));
            row.put("move",moves.get(id));
            row.put("nav",values.get(id));
            row.put("days",dates.getOrDefault(id,Set.of()).size());
            row.put("eligible",eligible.contains(id));
            row.put("lag",navDate!=null&&latest.containsKey(id)&&latest.get(id).compareTo(navDate)<0);
            var held=holdings.getOrDefault(id,NONE);
            var industry=industries.getOrDefault(id,NONE);
            var ann=notices.getOrDefault(id,NONE);
            row.put("holdings",held.count);row.put("holdingDate",held.date);
            row.put("industries",industry.count);row.put("industryDate",industry.date);
            row.put("announcements",ann.count);row.put("announcementDate",ann.date);
            rows.add(row);
        }
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("funds",rows);result.put("companies",companies);result.put("types",types);
        result.put("navDate",navDate);result.put("commonDate",common.isEmpty()?null:common.last());
        result.put("factorDate",db.queryForObject("""
            SELECT MAX(v.value_date) FROM ua_factor_value v JOIN ua_fund u ON u.id=v.target_id
            JOIN ua_factor f ON v.factor_id=f.id WHERE f.status='ACTIVE' AND u.status=1 AND v.target_type='FUND'
            """,String.class));
        result.put("indices",db.queryForList("""
            SELECT q.index_code code,q.index_name name,s.n days,s.lastDate FROM ua_index_quote q
            JOIN (SELECT index_code,COUNT(*) n,MAX(quote_day) lastDate FROM ua_index_quote GROUP BY index_code) s
              ON q.index_code=s.index_code AND q.quote_day=s.lastDate ORDER BY q.index_code
            """));
        return ApiResponse.ok(result);
    }

    public record Batch(String kind,String source,List<List<String>> rows,String mode,String version,String token){}
    public record State(String code,Integer status,String version){}
    private record Report(int line,String action,String message){}
    private record Change(Profile profile,Entry previous){}
    private record Preview(String token,int added,int updated,int errors,int replaced,List<Report> rows){}

    private static String text(String input,int max,boolean required,String name){
        String s=value(input);
        require(!required||!s.isEmpty(),name+"不能为空");
        require(s.length()<=max,name+"最多 "+max+" 个字符");
        require(s.chars().noneMatch(c->Character.isISOControl(c)||c=='<'||c=='>'),name+"含不支持的字符");
        return s;
    }
    private static String date(String s,String label){
        if(s.isEmpty())return "";
        try{
            require(s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")&&LocalDate.parse(s).getYear()>=1000,label+"请用 YYYY-MM-DD");
        }catch(DateTimeParseException ex){throw new BusinessException(400,label+"不是有效日期");}
        return s;
    }
    // Master imports use names; reject ambiguous identities instead of silently assigning one at random.
    private static final class Directory {
        final Map<String,Long> companies=new HashMap<>(),managers=new HashMap<>();
        Directory(JdbcTemplate db){
            db.query("SELECT id,company_name FROM ua_company WHERE status=1",
                    r->{companies.merge(r.getString(2),r.getLong(1),(x,y)->-1L);});
            db.query("SELECT id,manager_name FROM ua_manager WHERE status=1",
                    r->{managers.merge(r.getString(2),r.getLong(1),(x,y)->-1L);});
        }
    }
    private static Profile parse(List<String> row,Entry existing,boolean merge,Directory names){
        String[] v=new String[12];
        for(int i=0;i<v.length;i++)v[i]=i<row.size()?value(row.get(i)):"";
        Profile old=existing==null?null:existing.profile;
        if(merge&&old!=null){
            if(v[5].isEmpty())v[5]=old.full;
            if(v[6].isEmpty())v[6]=old.managers;
            if(v[7].isEmpty())v[7]=old.start;
            if(v[8].isEmpty())v[8]=old.bank;
            if(v[9].isEmpty())v[9]=old.bench;
            if(v[10].isEmpty()&&v[11].isEmpty()){v[10]=old.scale;v[11]=old.scaleDate;}
        }
        String name=text(v[1],160,true,"基金简称");
        String type=text(v[2],60,true,"基金类型");
        require(v[3].matches("[Rr]?[1-5]"),"风险等级请填 R1 至 R5 或 1 至 5");
        int risk=v[3].charAt(v[3].length()-1)-'0';
        String company=text(v[4],160,true,"基金公司");
        require(names.companies.getOrDefault(company,0L)>=0,"存在同名公司，请先核对档案");
        var managers=new LinkedHashSet<String>();
        if(!v[6].isEmpty()){
            for(String m:v[6].split("[、;；，,]",-1)){
                m=text(m,96,true,"经理姓名");
                require(managers.add(m),"同一档案中经理姓名重复");
                require(names.managers.getOrDefault(m,0L)>=0,"存在同名经理 "+m+"，请先核对身份");
            }
        }
        String start=date(v[7],"成立日期"),scaleDate=date(v[11],"规模披露日");
        require(v[10].isEmpty()==scaleDate.isEmpty(),"规模与规模披露日须同时填写或留空");
        if(!v[10].isEmpty()){
            require(v[10].matches("[0-9]{1,16}(\\.[0-9]{1,4})?"),"规模以亿元为单位，请填非负数，最多 4 位小数");
            require(start.isEmpty()||scaleDate.compareTo(start)>=0,"规模披露日不能早于成立日期");
        }
        return new Profile(v[0],name,type,risk,company,text(v[5],350,false,"基金全称"),String.join("、",managers),start,
                text(v[8],120,false,"托管机构"),text(v[9],4000,false,"业绩比较基准"),v[10],scaleDate);
    }
    private Preview inspect(Batch b,long actor,Map<String,Entry> funds,Directory names,List<Change> changes){
        require(b!=null&&"FUND".equals(b.kind),"请选择基金档案");
        var rows=b.rows;
        require(rows!=null&&!rows.isEmpty()&&rows.size()<=2000,"每批可导入 1 至 2000 条档案");
        String source=text(b.source,120,true,"数据来源");
        String mode=value(b.mode);
        if(mode.isEmpty())mode="upsert";
        require(Set.of("create","edit","upsert").contains(mode),"不支持该维护方式");
        boolean merge=mode.equals("upsert");
        require(merge||rows.size()==1,"单条编辑只能提交一只基金");
        var counts=new HashMap<String,Integer>();
        for(var row:rows)if(row!=null&&!row.isEmpty())counts.merge(value(row.getFirst()),1,Integer::sum);
        var reports=new ArrayList<Report>();
        int line=0,added=0,updated=0,errors=0;
        for(var row:rows){
            line++;
            try{
                require(row!=null&&row.size()>=5&&row.size()<=12,"请提供 5 至 12 列，前五列必填");
                String code=value(row.getFirst());
                require(code.matches("[0-9]{6}"),"基金代码须为 6 位数字，保留前导 0");
                require(counts.get(code)==1,"本批次基金代码重复");
                var old=funds.get(code);
                require(!mode.equals("create")||old==null,"该代码已存在，请编辑已有档案");
                require(!mode.equals("edit")||(old!=null&&old.version.equals(b.version)),"档案不存在、代码被修改或资料已更新，请刷新");
                var p=parse(row,old,merge,names);
                changes.add(new Change(p,old));
                if(old==null)added++;else updated++;
                String message=old==null?"新增并启用，需补充净值":old.status==0?"更新档案，保留停用状态":"更新已有档案";
                if(old!=null&&merge)message+="，空白保留原值";
                if(!names.companies.containsKey(p.company))message+="，将新建公司";
                if(!p.managers.isEmpty()&&Arrays.stream(p.managers.split("、")).anyMatch(m->!names.managers.containsKey(m)))
                    message+="，将新建经理";
                reports.add(new Report(line,old==null?"ADD":"UPDATE",message));
            }catch(BusinessException ex){
                errors++;
                reports.add(new Report(line,"ERROR",ex.getMessage()));
            }
        }
        String token=errors==0?digest(List.of("FUND",actor,source,mode,changes,reports)):"";
        return new Preview(token,added,updated,errors,0,reports);
    }
    @PostMapping("/preview")
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public ApiResponse<?> preview(@RequestHeader("Authorization") String h,@RequestBody Batch b){
        long actor=admin(h);
        return ApiResponse.ok(inspect(b,actor,entries(),new Directory(db),new ArrayList<>()));
    }

    private long company(String name){
        String code="C"+UUID.randomUUID().toString().replace("-","").substring(0,30);
        db.update("INSERT INTO ua_company(company_code,company_name) VALUES(?,?)",code,name);
        return db.queryForObject("SELECT id FROM ua_company WHERE company_code=?",Long.class,code);
    }
    private long manager(String name){
        String code="M"+UUID.randomUUID().toString().replace("-","").substring(0,30);
        db.update("INSERT INTO ua_manager(manager_code,manager_name) VALUES(?,?)",code,name);
        return db.queryForObject("SELECT id FROM ua_manager WHERE manager_code=?",Long.class,code);
    }
    private void apply(Change change,Directory names,String batchNo){
        var p=change.profile;
        long company=names.companies.computeIfAbsent(p.company,this::company);
        long id;
        if(change.previous==null){
            // This mandatory FK row identifies the local source. Do not claim an external NAV or fabricate a hash for it.
            db.update("""
                INSERT INTO ua_source(code,profile_url,profile_sha256,nav_url,nav_sha256,fetched_at)
                VALUES(?,?,?,'','',?)
                """,p.code,"urn:wealthmate:research-batch:"+batchNo,digest(p),OffsetDateTime.now().withNano(0).toString());
            db.update("""
                INSERT INTO ua_fund(fund_code,fund_name,full_name,fund_type,risk_level,company_id,inception_date,
                                    custodian,benchmark,aum_100m,aum_date,status,source)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,1,'ADMIN')
                """,p.code,p.name,nullable(p.full),p.type,p.risk,company,nullable(p.start),nullable(p.bank),
                    nullable(p.bench),nullable(p.scale),nullable(p.scaleDate));
            id=db.queryForObject("SELECT id FROM ua_fund WHERE fund_code=?",Long.class,p.code);
        }else{
            id=change.previous.id;
            db.update("""
                UPDATE ua_fund SET fund_name=?,full_name=?,fund_type=?,risk_level=?,company_id=?,inception_date=?,
                                   custodian=?,benchmark=?,aum_100m=?,aum_date=? WHERE id=?
                """,p.name,nullable(p.full),p.type,p.risk,company,nullable(p.start),nullable(p.bank),
                    nullable(p.bench),nullable(p.scale),nullable(p.scaleDate),id);
            if(p.managers.equals(change.previous.profile.managers))return;
        }
        // Preserve all prior links. A roster edit does not establish historical appointment dates.
        db.update("UPDATE ua_manager_link SET current_flag=0 WHERE fund_id=? AND current_flag=1",id);
        if(!p.managers.isEmpty())for(String name:p.managers.split("、")){
            long manager=names.managers.computeIfAbsent(name,this::manager);
            db.update("""
                INSERT INTO ua_manager_link(fund_id,manager_id,current_flag) VALUES(?,?,1)
                ON DUPLICATE KEY UPDATE current_flag=1
                """,id,manager);
        }
    }
    private ApiResponse<?> receipt(String batch,long actor,String source,int count){
        db.update("""
            INSERT INTO ua_research_batch(batch_no,kind,user_id,from_day,to_day,row_count,source_name)
            VALUES(?,'FUND',?,CURRENT_DATE,CURRENT_DATE,?,?)
            """,batch,actor,count,source);
        return ApiResponse.ok(Map.of("batchNo",batch,"rowCount",count));
    }
    private void lock(){
        // Take the same lock order as NAV ingestion before checking versions and dependent records.
        NavFactorCalculator.lock(db);
        db.queryForList("SELECT id FROM ua_fund ORDER BY id FOR UPDATE",Long.class);
    }
    @PostMapping("/import")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ApiResponse<?> upload(@RequestHeader("Authorization") String h,@RequestBody Batch b){
        long actor=admin(h);
        lock();
        var names=new Directory(db);
        var changes=new ArrayList<Change>();
        var result=inspect(b,actor,entries(),names,changes);
        require(result.errors==0,"档案存在校验错误，请重新预览");
        if(!result.token.equals(b.token))throw new BusinessException(409,"档案或预览内容已变化，请重新预览");
        String batch="RD-"+UUID.randomUUID();
        for(var change:changes)apply(change,names,batch);
        return receipt(batch,actor,value(b.source),changes.size());
    }

    private void checkDisable(Entry entry){
        long id=entry.id;
        require(db.queryForObject("SELECT COUNT(*) FROM ua_fund WHERE status=1",Integer.class)>1,
                "至少保留一只启用基金");
        require(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM wm_team_fund WHERE fund=? AND state<>'已移出')
                OR EXISTS(SELECT 1 FROM wm_team_event WHERE fund=? AND closed IS NULL)
                OR EXISTS(SELECT 1 FROM ua_portfolio_item WHERE fund_id=?)
                OR EXISTS(SELECT 1 FROM strategy_holding WHERE fund_id=?)
                OR EXISTS(SELECT 1 FROM portfolio_holding WHERE fund_id=?)
                OR EXISTS(SELECT 1 FROM account_position WHERE fund_id=? AND share_amount>0)
                OR EXISTS(SELECT 1 FROM ua_handoff WHERE JSON_SEARCH(packet,'one',?,NULL,'$.body.basket.items[*].code') IS NOT NULL)
            """,Integer.class,id,id,id,id,id,id,entry.profile.code)==0,
            "该基金仍被团队池、研究组合、交接方案、策略、产品或客户持仓引用，暂不能停用");
        require(db.queryForObject("""
            SELECT COUNT(*) FROM (
                SELECT n.fund_id FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id
                WHERE f.status=1 AND n.daily_growth_rate IS NOT NULL GROUP BY n.fund_id HAVING COUNT(*)>=252
            ) eligible WHERE eligible.fund_id<>?
            """,Integer.class,id)>0,"停用后将没有可用的 252 日研究样本，请先补齐其他基金净值");
    }
    @PostMapping("/status")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ApiResponse<?> status(@RequestHeader("Authorization") String h,@RequestBody State state){
        long actor=admin(h);
        require(state!=null&&state.status!=null&&(state.status==1||state.status==0),"请选择启用或停用");
        lock();
        var entry=entries().get(state.code);
        if(entry==null||!entry.version.equals(state.version))throw new BusinessException(409,"档案已变化，请刷新后重试");
        require(entry.status!=state.status,"状态未变化，请刷新");
        if(state.status==0)checkDisable(entry);
        db.update("UPDATE ua_fund SET status=? WHERE id=?",state.status,entry.id);
        return receipt("RD-"+UUID.randomUUID(),actor,(state.status==1?"启用基金 ":"停用基金 ")+entry.profile.code,1);
    }
}
