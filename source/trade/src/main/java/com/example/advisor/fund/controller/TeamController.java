package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;
import java.math.BigDecimal;

/** Single-institution research. Never join by fund name, portfolio title or username. */
@RestController
@RequestMapping("/api/team")
@ConditionalOnProperty(name="advisor.unified",havingValue="true")
public class TeamController {
    private final AuthService auth;
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    public TeamController(AuthService a,JdbcTemplate d,ObjectMapper m){auth=a;db=d;mapper=m;}
    private long actor(String token){
        var user=auth.getUserInfo(token,null);
        if(!user.getRoles().contains("RESEARCHER"))throw new BusinessException(403,"仅限投研账号");
        return user.getUserId();
    }
    static void require(boolean ok,String message){if(!ok)throw new BusinessException(400,message);}
    static String text(JsonNode b,String k,int n){
        var v=b.path(k);String s=v.asText("").strip();
        require(v.isTextual()&&!s.isBlank()&&s.length()<=n,"请填写完整，文字限 "+n+" 字");
        return s;
    }
    private LocalDate date(JsonNode b,String key){
        try{return LocalDate.parse(b.path(key).asText());}
        catch(Exception bad){throw new BusinessException(400,"请填写有效日期");}
    }
    private BigDecimal limit(JsonNode b,String k,double min,double max){
        var v=b.path(k);
        if(v.isNull()||v.isMissingNode())return null;
        var x=v.decimalValue();
        require(v.isNumber()&&x.scale()<=3&&x.doubleValue()>=min&&x.doubleValue()<=max,"阈值应在 "+min+" 到 "+max+" 之间，最多三位小数");
        return x;
    }
    private JsonNode parse(Object s){
        try{return mapper.readTree(String.valueOf(s));}catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private List<Map<String,Object>> rows(String q,Object... args){
        var data=db.queryForList(q,args);
        for(var row:data)for(var key:List.of("payload","evidence","result","reasons","entryScore","config"))
            if(row.get(key)!=null)row.put(key,parse(row.get(key)));
        return data;
    }
    private static final String POOL="""
        SELECT (SELECT snapshot FROM wm_screen_entry z WHERE z.fund=t.fund ORDER BY z.rev DESC LIMIT 1) entryScore,t.fund,t.rev,t.state,t.thesis,t.risk,t.cycle,CAST(t.due AS CHAR) due,CAST(t.last_review AS CHAR) reviewed,
        t.dd,t.vol,t.floor_ret floorRet,CAST(t.added AS CHAR) added,CAST(t.changed AS CHAR) changed,
        f.fund_code code,f.fund_name name,f.fund_type type,COALESCE(NULLIF(u.display_name,''),u.username) editor
        FROM wm_team_fund t JOIN ua_fund f ON f.id=t.fund JOIN ua_user u ON u.id=t.editor
        """;
    private Map<String,Object> locked(long fund){
        var list=rows(POOL+" WHERE t.fund=? FOR UPDATE",fund);
        require(!list.isEmpty(),"请先加入团队基金池");return list.getFirst();
    }
    private void log(long fund,long user,String verb){
        db.update("INSERT INTO wm_team_log(fund,actor,verb,payload) VALUES(?,?,?,?)",fund,user,verb,mapper.valueToTree(locked(fund)).toString());
    }
    private ObjectNode cached;
    private long cachedUntil;
    private synchronized ObjectNode market(boolean refresh){
        if(refresh||cached==null||System.nanoTime()>cachedUntil){
            cached=Screening.market(db,mapper);
            cachedUntil=System.nanoTime()+30_000_000_000L;
        }
        return cached;
    }
    private ObjectNode rule(boolean lock){
        var row=rows("SELECT version,config FROM wm_screen_rule ORDER BY version DESC LIMIT 1"+(lock?" FOR UPDATE":"")).getFirst();
        return ((ObjectNode)row.get("config")).put("version",((Number)row.get("version")).intValue());
    }
    private ObjectNode scores(ObjectNode c,boolean refresh){
        return Screening.evaluate(market(refresh),c,c.get("version").intValue());
    }
    static String publishPolicy(String configured){
        if(configured==null)configured=System.getenv("WM_PUBLISH_DEFAULT");
        return "warn".equals(configured)?"warn":"strict";
    }
    @PostMapping("/rule") @Transactional
    public ApiResponse<?> updateRule(@RequestHeader("Authorization") String token,@RequestBody JsonNode body){
        long uid=actor(token);
        var prev=rule(true);
        int version=prev.get("version").intValue();
        require(body.path("version").asInt()==version,"标准已被更新，请刷新后重试");
        var config=body.deepCopy();
        Screening.validate(config);
        if(config.has("publishPolicy")){
            require(Set.of("strict","warn").contains(config.path("publishPolicy").asText()),"交接规则仅支持严格校验或提醒确认");
        }else if(prev.has("publishPolicy")){
            ((ObjectNode)config).set("publishPolicy",prev.get("publishPolicy"));
        }
        ((ObjectNode)config).remove("version");
        db.update("INSERT INTO wm_screen_rule(version,config,author) VALUES(?,?,?)",version+1,config.toString(),uid);
        monitor();
        return ApiResponse.ok(version+1);
    }
    private void remember(long id,JsonNode assessment){
        db.update("INSERT INTO wm_screen_monitor(fund,assessment) VALUES(?,?) ON DUPLICATE KEY UPDATE assessment=VALUES(assessment)",id,assessment.toString());
    }
    private void admission(long id,JsonNode b,ObjectNode c,ObjectNode score,int rev,boolean snapshot){
        require(score!=null&&score.get("errors").isEmpty(),"未通过准入核验，请检查团队标准和基金指标");
        require(!b.has("ruleVersion")||b.path("ruleVersion").asInt()==c.path("version").asInt(),"入池标准已变化，请重新评估");
        if(b.has("evaluated"))require(b.path("evaluated").equals(score),"评估数据已变化，请刷新后重新评估");
        if(snapshot){
            remember(id,score);
            var entry=score.deepCopy();
            entry.set("config",c);
            if(!score.path("advice").asText().equals(b.path("state").asText()))
                entry.put("judgment",text(b,b.has("judgment")?"judgment":"thesis",800));
            db.update("INSERT INTO wm_screen_entry(fund,rev,snapshot) VALUES(?,?,?)",id,rev,entry.toString());
        }
    }
    @PostMapping("/pool") @Transactional
    public ApiResponse<?> save(@RequestHeader("Authorization") String token,@RequestBody JsonNode b){
        long user=actor(token),id=b.path("fund").asLong();
        var c=rule(true);
        int rev=b.path("rev").asInt(-1),days=b.path("cycle").asInt();
        require(!db.queryForList("SELECT id FROM ua_fund WHERE id=? AND status=1 FOR UPDATE",id).isEmpty(),"该基金不可用");
        var old=rows(POOL+" WHERE t.fund=? FOR UPDATE",id);
        require(old.isEmpty()?rev==0:old.getFirst().get("rev").equals(rev),"研究档案已更新，请刷新");
        String state=text(b,"state",12);
        require(Set.of("正式入池","重点观察","已移出").contains(state),"请选择研究状态");
        boolean removed=state.equals("已移出");
        if(removed)require(rev>0&&db.queryForObject("SELECT COUNT(*) FROM wm_team_event WHERE fund=? AND closed IS NULL",Integer.class,id)==0,"请先完成待复评事项");
        require(days>0&&days<=730,"复评周期为 1 至 730 天");
        LocalDate due=date(b,"due");
        boolean readd=rev>0&&"已移出".equals(old.getFirst().get("state"))&&!removed;
        db.update("""
            INSERT INTO wm_team_fund(fund,rev,state,thesis,risk,cycle,due,dd,vol,floor_ret,editor)
            VALUES(?,1,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE rev=rev+1,state=VALUES(state),thesis=VALUES(thesis),
            risk=VALUES(risk),cycle=VALUES(cycle),due=VALUES(due),dd=VALUES(dd),vol=VALUES(vol),
            floor_ret=VALUES(floor_ret),editor=VALUES(editor),added=IF(?,NOW(),added)
            """,id,state,text(b,"thesis",800),text(b,"risk",600),days,due,limit(b,"dd",0.001,100),limit(b,"vol",0.001,1000),limit(b,"floorRet",-100,1000),user,readd);
        if(!removed&&(rev==0||readd||(!state.equals(old.getFirst().get("state"))&&state.equals("正式入池")))){
            var current=(ObjectNode)scores(c,true).get(""+id);
            admission(id,b,c,current,rev+1,rev==0||readd);
        }
        log(id,user,removed?"移出基金池":rev==0||readd?"加入基金池":"更新档案");
        if(!removed)scan(locked(id));
        return ApiResponse.ok(id);
    }

    // Keep the newest simulation only. A published product has its own weights and lifecycle.
    private List<Map<String,Object>> links(){
        var data=rows("""
            SELECT CONCAT('S',s.portfolio_id,'v',s.revision) ref,s.portfolio_id pid,s.revision rev,p.name,
              IF(w.digest IS NULL,'模拟组合','已交接') stage,i.fund_id fund,i.weight,0 accounts,m.reasons
            FROM ua_simulation s JOIN ua_portfolio p ON p.id=s.portfolio_id
            JOIN ua_portfolio_item i ON i.portfolio_id=p.id
            LEFT JOIN wm_team_plan m ON m.pid=p.id AND m.rev=s.revision
            LEFT JOIN wm_publication w ON w.portfolio_id=p.id AND w.revision=s.revision
            WHERE NOT EXISTS (SELECT 1 FROM ua_handoff j WHERE j.parent_digest=w.digest AND j.product_id IS NOT NULL)
            ORDER BY p.id,i.sort_no,i.id
            """);
        data.addAll(rows("""
            SELECT CONCAT('P',p.id,'v',p.version) ref,w.portfolio_id pid,w.revision rev,p.product_name name,
             p.id product,p.version productVersion,p.status stage,CAST(p.listed_time AS CHAR) listed,
             i.fund_id fund,ROUND(i.target_weight*100,4) weight,m.reasons,
             (SELECT COUNT(*) FROM account_position a JOIN wealth_account wa ON wa.id=a.wealth_account_id
              WHERE wa.product_id=p.id AND a.fund_id=i.fund_id AND a.share_amount>0) accounts
            FROM wm_publication w JOIN ua_handoff j ON j.parent_digest=w.digest AND j.stage='SIGNAL'
            JOIN portfolio_product p ON p.id=j.product_id JOIN portfolio_holding i ON i.product_id=p.id
            LEFT JOIN wm_team_plan m ON m.pid=w.portfolio_id AND m.rev=w.revision
            WHERE p.status NOT IN ('OFFLINE','TERMINATED','REJECTED') OR EXISTS(
              SELECT 1 FROM account_position a JOIN wealth_account wa ON wa.id=a.wealth_account_id
              WHERE wa.product_id=p.id AND a.share_amount>0)
            ORDER BY p.id,i.sort_no,i.id
            """));
        return data;
    }
    @GetMapping @Transactional(readOnly=true)
    public ApiResponse<?> all(@RequestHeader("Authorization") String token){
        long user=actor(token);
        var c=rule(false);
        return ApiResponse.ok(Map.of("publishPolicy",publishPolicy(c.path("publishPolicy").textValue()),"rule",c,"scores",scores(c,false),"versions",rows("SELECT version,config,CAST(created AS CHAR) created FROM wm_screen_rule ORDER BY version DESC"),"today",LocalDate.now().toString(),"pool",rows(POOL+" ORDER BY t.changed DESC,t.fund"),
          "links",links(),"history",rows("""
          SELECT l.id,l.fund,l.payload,l.verb,CAST(l.created AS CHAR) stamp,COALESCE(NULLIF(u.display_name,''),u.username) author
          FROM wm_team_log l JOIN ua_user u ON u.id=l.actor ORDER BY l.id DESC
          """),"events",rows("""
          SELECT e.id,e.fund,e.kind,CAST(e.event_day AS CHAR) day,e.detail,e.evidence,CAST(e.created AS CHAR) stamp,
           COALESCE(NULLIF(a.display_name,''),a.username,'系统监测') author,CAST(e.closed AS CHAR) closed,
           COALESCE(NULLIF(r.display_name,''),r.username) reviewer,e.result
          FROM wm_team_event e LEFT JOIN ua_user a ON a.id=e.reporter LEFT JOIN ua_user r ON r.id=e.reviewer ORDER BY e.id DESC
          """),"plans",rows("""
          SELECT m.pid,m.rev,m.event_id eventId,m.source_key sourceKey,p.name,
            (s.revision=m.rev) currentRev,w.digest FROM wm_team_plan m
          LEFT JOIN ua_portfolio p ON p.id=m.pid LEFT JOIN ua_simulation s ON s.portfolio_id=m.pid
          LEFT JOIN wm_publication w ON w.portfolio_id=m.pid AND w.revision=m.rev
          WHERE m.event_id IS NOT NULL AND (s.revision=m.rev OR w.digest IS NOT NULL) ORDER BY m.pid DESC,m.rev DESC
          """)));
    }
    private int insert(Map<String,Object> pool,String kind,LocalDate day,String detail,Long user,String salt){
        return db.update("""
            INSERT INTO wm_team_event(fund,kind,event_day,detail,reporter,evidence,fingerprint)
            VALUES(?,?,?,?,?,?,SHA2(?,256)) ON DUPLICATE KEY UPDATE id=id
            """,pool.get("fund"),kind,day,detail,user,mapper.valueToTree(pool).toString(),pool.get("fund")+"|"+kind+"|"+day+"|"+salt);
    }
    @PostMapping("/event") @Transactional
    public ApiResponse<?> event(@RequestHeader("Authorization") String token,@RequestBody JsonNode b){
        long user=actor(token);
        var f=locked(b.path("fund").asLong());
        require(!"已移出".equals(f.get("state")),"该基金已移出");
        String kind=text(b,"kind",40),detail=text(b,"detail",1000);
        require(Set.of("基金经理变更","重大公告","费率变更","风格变化","主动复评").contains(kind),"请选择事项类别");
        var d=date(b,"day");
        require(!d.isAfter(LocalDate.now()),"事件日期不能晚于今天");
        insert(f,kind,d,detail,user,detail);
        return ApiResponse.ok(null);
    }
    @Scheduled(fixedDelay=300000,initialDelay=20000)
    @Transactional
    public void monitor(){
        var c=rule(true);
        var ids=db.queryForList("SELECT fund FROM wm_team_fund WHERE state<>'已移出' ORDER BY fund",Long.class);
        if(ids.isEmpty())return;
        var scores=scores(c,true);
        for(long id:ids){
            var f=locked(id);
            scan(f);
            var old=(JsonNode)f.get("entryScore");
            var now=scores.path(""+id);
            if(now.isMissingNode())continue;
            var previous=db.queryForList("SELECT assessment FROM wm_screen_monitor WHERE fund=?",String.class,id);
            JsonNode prior=previous.isEmpty()?old:parse(previous.getFirst());
            boolean updated=prior!=null&&prior.path("version").asInt()!=c.path("version").asInt();
            boolean invalid=!now.get("errors").isEmpty();
            boolean below=now.path("score").asInt()<c.path("observe").asInt();
            if(previous.isEmpty()||!now.equals(prior))remember(id,now);
            boolean broken=invalid&&(prior==null||updated||!prior.path("errors").equals(now.get("errors")));
            boolean dropped=below&&prior!=null&&(prior.path("score").asInt()>=c.path("observe").asInt()
                ||(updated&&!"暂不推荐".equals(prior.path("advice").asText())));
            if(!broken&&!dropped)continue;
            String kind="准入复核";
            if(db.queryForObject("SELECT COUNT(*) FROM wm_team_event WHERE fund=? AND kind=? AND closed IS NULL",Integer.class,id,kind)>0)continue;
            f.put("assessment",now);f.put("previousScore",prior);
            String reason=invalid?now.get("errors").toString():"评分 "+now.path("score").asInt()+" 低于观察线 "+c.get("observe");
            String note=(updated?"团队标准变化 · ":"")+"V"+c.get("version")+" · "+reason+"。请复核原配置依据。";
            String key=f.get("rev")+"|"+c.get("version")+"|"+now;
            insert(f,kind,LocalDate.now(),note,null,key);
        }
    }
    @PostMapping("/scan") @Transactional
    public ApiResponse<?> rescan(@RequestHeader("Authorization") String token){actor(token);monitor();return ApiResponse.ok(null);}
    private void scan(Map<String,Object> f){
        if("已移出".equals(f.get("state")))return;
        var due=LocalDate.parse(f.get("due").toString());
        if(!due.isAfter(LocalDate.now()))insert(f,"定期复评",due,"已到计划复评日，请复核入池理由和组合配置。",null,"cycle");
        if(f.get("dd")==null&&f.get("vol")==null&&f.get("floorRet")==null)return;
        var points=db.queryForList("SELECT nav_date,daily_growth_rate FROM ua_nav WHERE fund_id=? AND daily_growth_rate IS NOT NULL ORDER BY nav_date DESC LIMIT 63",f.get("fund"));
        if(points.size()<63)return;
        double unit=1,peak=1,dd=0,sum=0,sq=0;
        for(var point:points.reversed()){
            double r=((Number)point.get("daily_growth_rate")).doubleValue();
            unit*=1+r/100;peak=Math.max(peak,unit);dd=Math.max(dd,100*(1-unit/peak));sum+=r;sq+=r*r;
        }
        LocalDate end=LocalDate.parse(points.getFirst().get("nav_date").toString());
        double vol=Math.sqrt(Math.max(0,(sq-sum*sum/63)*252/62));
        var triggers=new ArrayList<String>();
        for(String field:List.of("dd","vol","floorRet")){
            if(f.get(field)==null)continue;
            double t=((Number)f.get(field)).doubleValue();
            double val=field.equals("dd")?dd:field.equals("vol")?vol:(unit-1)*100;
            boolean low=field.equals("floorRet");
            if(low?val<t:val>t)triggers.add(String.format(Locale.ROOT,"%s %.3f%% %s %s%%",low?"区间收益":field.equals("dd")?"最大回撤":"年化波动率",val,low?"<":">",f.get(field)));
        }
        if(!triggers.isEmpty())insert(f,"指标异动",end,"近 63 个净值日 · "+String.join("，",triggers),null,String.join(",",triggers));
    }
    @PostMapping("/review") @Transactional
    public ApiResponse<?> review(@RequestHeader("Authorization") String token,@RequestBody JsonNode b){
        long user=actor(token),id=b.path("event").asLong(),fund=b.path("fund").asLong();
        var c=rule(true);
        var pool=locked(fund);
        require(pool.get("rev").equals(b.path("rev").asInt()),"基金档案已变化，请刷新后重新确认");
        require(!db.queryForList("SELECT id FROM wm_team_event WHERE id=? AND fund=? AND closed IS NULL FOR UPDATE",id,fund).isEmpty(),"事件已处理或不存在");
        String conclusion=text(b,"conclusion",800),state=text(b,"state",12);
        require(Set.of("正式入池","重点观察").contains(state),"请选择后续状态");
        if(state.equals("正式入池")&&(!state.equals(pool.get("state"))||db.queryForObject("SELECT kind FROM wm_team_event WHERE id=?",String.class,id).equals("准入复核")))
            admission(fund,b,c,(ObjectNode)scores(c,true).get(""+fund),0,false);
        var next=date(b,"next");
        require(next.isAfter(LocalDate.now()),"下次复评日须晚于今天");
        var decisions=b.path("decisions");
        require(decisions.isArray(),"请逐项确认");
        var result=mapper.createObjectNode().put("conclusion",conclusion).put("state",state).put("next",next.toString());
        result.set("before",mapper.valueToTree(pool));
        var out=result.putArray("decisions");
        var all=links();
        for(var row:all){
            if(((Number)row.get("fund")).longValue()!=fund)continue;
            var item=decisions.path(out.size());
            require(row.get("ref").equals(item.path("ref").asText())&&row.get("stage").equals(item.path("stage").asText())
              && ((Number)row.get("accounts")).longValue()==item.path("accounts").asLong(-1),"组合或持仓已发生变化，请刷新后重新确认");
            String choice=text(item,"choice",12);
            require(Set.of("维持配置","持续观察","调整权重","替换基金").contains(choice),"请选择每个组合的决策");
            var d=out.addObject().put("choice",choice).put("reason",text(item,"reason",400));
            d.set("link",mapper.valueToTree(row));
            var basket=d.putArray("basket");
            for(var part:all)if(part.get("ref").equals(row.get("ref")))basket.addObject()
              .put("id",((Number)part.get("fund")).longValue()).put("weight",((Number)part.get("weight")).doubleValue());
        }
        require(out.size()==decisions.size(),"关联组合已变化，请刷新");
        db.update("UPDATE wm_team_event SET reviewer=?,closed=NOW(),result=? WHERE id=?",user,result.toString(),id);
        db.update("UPDATE wm_team_fund SET last_review=CURRENT_DATE,due=?,state=?,editor=?,rev=rev+1 WHERE fund=?",next,state,user,fund);
        log(fund,user,"复评归档 #"+id);
        return ApiResponse.ok(id);
    }
    // Called in the original simulation transaction. A new proposal never mutates the source product.
    static void storePlan(JdbcTemplate db,long pid,long rev,List<Long> ids,List<BigDecimal> weights,JsonNode body){
        var reasons=JsonNodeFactory.instance.objectNode();
        for(long id:ids){
            var item=body.path("reasons").path(""+id);
            if(!item.isObject())continue;
            String role=item.path("role").asText("").strip(),why=item.path("why").asText("").strip();
            require(role.length()<=40&&why.length()<=300,"配置理由过长");
            if(!role.isEmpty()||!why.isEmpty())reasons.putObject(""+id).put("role",role).put("why",why);
        }
        Long event=null;String source=null;
        if(rev>1){
            var prior=db.queryForList("SELECT event_id,source_key FROM wm_team_plan WHERE pid=? AND rev=?",pid,rev-1);
            if(!prior.isEmpty()){
                event=(Long)prior.getFirst().get("event_id");source=(String)prior.getFirst().get("source_key");
            }
        }else if(body.path("origin").isObject()){
            event=body.path("origin").path("event").asLong();
            source=text(body.path("origin"),"ref",120);
        }
        if(event!=null){
            var snapshots=db.queryForList("SELECT result FROM wm_team_event WHERE id=? AND closed IS NOT NULL",String.class,event);
            require(!snapshots.isEmpty(),"找不到复评记录");
            boolean valid=false;
            try {
                for(var d:new ObjectMapper().readTree(snapshots.getFirst()).path("decisions")){
                    var link=d.path("link");
                    if(!source.equals(link.path("ref").asText()))continue;
                    int i=ids.indexOf(link.path("fund").asLong());
                    valid=switch(d.path("choice").asText()){
                        case "调整权重" -> i>=0&&weights.get(i).compareTo(link.path("weight").decimalValue())!=0;
                        case "替换基金" -> i<0&&ids.stream().anyMatch(id->!d.path("basket").findValues("id").stream().anyMatch(n->n.asLong()==id));
                        default -> false;
                    };
                }
            }catch(java.io.IOException e){throw new IllegalStateException(e);}
            require(valid,"请先按复评结论修改目标基金的权重，或移除原基金并加入新基金");
        }
        db.update("INSERT INTO wm_team_plan(pid,rev,reasons,event_id,source_key) VALUES(?,?,?,?,?)",pid,rev,reasons.toString(),event,source);
    }
}
