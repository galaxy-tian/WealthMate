package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Joint research workspace. The bearer identity, not request data, determines ownership. */
@RestController
@RequestMapping("/api/research-activity")
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
public class ResearchActivityController {
    private final AuthService auth;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private static final Set<String> CATEGORIES = Set.of("基金分析","筛选策略","组合讨论","研究问答");

    public ResearchActivityController(AuthService auth,JdbcTemplate db,ObjectMapper json) {
        this.auth=auth; this.db=db; this.json=json;
    }
    private long actor(String header, boolean reviewer) {
        var user=auth.getUserInfo(header,null);
        boolean allowed=reviewer
                ? user.getRoles().stream().anyMatch(Set.of("ADMIN","SUPER_ADMIN")::contains)
                : user.getRoles().contains("RESEARCHER");
        if(!allowed) throw new BusinessException(403,reviewer?"需管理员审核权限":"请使用研究员入口");
        return user.getUserId();
    }
    private void lock(long id) {
        db.queryForObject("SELECT id FROM ua_user WHERE id=? AND status=1 FOR UPDATE",Long.class,id);
    }
    static void check(boolean pass,String reason) {
        if(!pass) throw new BusinessException(400,reason);
    }
    static String val(JsonNode input, String field, int min, int max) {
        String value=input.path(field).asText("").trim();
        check(value.length()>=min && value.length()<=max,"请检查 "+field+" 内容长度");
        return value;
    }
    private ObjectNode parse(String text) {
        try {
            return (ObjectNode)json.readTree(text);
        } catch(Exception ex) {throw new BusinessException(409,"记录格式已改变，请重新保存");}
    }
    private List<Long> selected(JsonNode body,int max) {
        List<Long> ids=new ArrayList<>();
        check(body.path("ids").isArray(),"缺少基金清单");
        for(JsonNode node:body.path("ids")){
            long id=node.asLong();
            check(!ids.contains(id) && activeFund(id),"无效或重复的基金");
            ids.add(id);
        }
        check(ids.size()>=2 && ids.size()<=max,"基金数量不符合要求");
        return ids;
    }
    private boolean activeFund(long id){
        return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM ua_fund WHERE id=? AND status=1)",Boolean.class,id));
    }
    private int period(JsonNode body) {
        int p=body.path("period").asInt();
        check(Set.of(63,126,252).contains(p),"只支持 63、126、252 个观测日");
        return p;
    }
    private List<ObjectNode> reports(Long user) {
        return db.query("""
                SELECT b.id,b.document,b.edition,b.verdict,b.opinion,
                   COALESCE(u.display_name,u.username) author,UNIX_TIMESTAMP(b.created_at)*1000 created,
                   UNIX_TIMESTAMP(b.reviewed_at)*1000 reviewed,COALESCE(v.display_name,v.username) reviewer
                FROM ua_research_brief b JOIN ua_user u ON b.researcher=u.id
                LEFT JOIN ua_user v ON b.review_by=v.id WHERE (? IS NULL OR b.researcher=?)
                ORDER BY b.id
                """,(rs,i)->{
            var report=parse(rs.getString("document"));
            report.put("id",rs.getString("id")).put("author",rs.getString("author"))
                    .put("time",rs.getLong("created")).put("v",rs.getInt("edition"));
            if(rs.getString("verdict")!=null)report.putObject("review").put("result",rs.getString("verdict"))
                    .put("time",rs.getLong("reviewed")).put("reviewer",rs.getString("reviewer")).put("note",rs.getString("opinion"));
            return report;
        },user,user);
    }
    private List<ObjectNode> stored(long user,boolean filters) {
        return db.query(filters?"""
                SELECT filter_id id,filter_condition doc,UNIX_TIMESTAMP(created_time)*1000 ts
                FROM user_saved_filter WHERE user_id=? AND JSON_VALID(filter_condition) ORDER BY filter_id DESC
                """:"""
                SELECT compare_id id,result_summary doc,UNIX_TIMESTAMP(created_time)*1000 ts
                FROM fund_compare_record WHERE user_id=? AND JSON_VALID(result_summary) ORDER BY compare_id DESC
                """,(rs,n)->parse(rs.getString("doc")).put("key",rs.getString("id")).put("time",rs.getLong("ts")),user);
    }

    @GetMapping
    @Transactional(readOnly=true)
    public ApiResponse<Map<String,Object>> workspace(@RequestHeader("Authorization") String h){
        long u=actor(h,false);
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("reports",reports(u));
        data.put("filters",stored(u,true));
        data.put("comparisons",stored(u,false));
        data.put("recent",db.queryForList("SELECT fund_id FROM user_recent_fund_view WHERE user_id=? ORDER BY view_time DESC,view_id DESC LIMIT 50",Long.class,u));
        data.put("imported",db.queryForObject("SELECT COUNT(*) FROM ua_research_import WHERE user_id=?",Integer.class,u)>0);
        data.put("notes",db.queryForList("""
                SELECT CAST(p.post_id AS CHAR) AS `key`, p.title,p.category cat,p.content body,IFNULL(p.tags,'') labels,
                  p.related_fund_id fund,p.user_id authorId,COALESCE(a.display_name,a.username) author,
                  (p.user_id=?) mine,(p.status='DRAFT') draft,UNIX_TIMESTAMP(p.updated_time)*1000 AS `time`,
                  (SELECT COUNT(*) FROM community_like l WHERE l.target_id=p.post_id AND l.target_type='POST') likes
                FROM community_post p JOIN ua_user a ON a.id=p.user_id
                WHERE p.status='PUBLISHED' OR (p.status='DRAFT' AND p.user_id=?) ORDER BY p.updated_time DESC,p.post_id DESC
                """,u,u));
        data.put("comments",db.queryForList("""
                SELECT CAST(c.post_id AS CHAR) AS `key`, c.content AS `text`, (c.user_id=?) mine,
                    COALESCE(a.display_name,a.username) author,UNIX_TIMESTAMP(c.created_time)*1000 AS `time`
                FROM community_comment c JOIN ua_user a ON a.id=c.user_id JOIN community_post p ON p.post_id=c.post_id
                WHERE p.status='PUBLISHED' AND c.status='ACTIVE' ORDER BY c.comment_id
                """,u));
        data.put("likes",db.queryForList("SELECT target_id FROM community_like WHERE target_type='POST' AND user_id=?",String.class,u));
        data.put("following",db.queryForList("SELECT author_id FROM community_author_follow WHERE user_id=?",Long.class,u));
        db.query("SELECT document,revision FROM ua_research_draft WHERE user_id=?",rs->{
            data.put("draft",parse(rs.getString(1)));data.put("draftRevision",rs.getLong(2));
        },u);
        return ApiResponse.ok(data);
    }

    private void store(long user,boolean filter,JsonNode b) {
        String name=val(b,"name",1,100);
        int days=period(b);
        ObjectNode item=json.createObjectNode().put("name",name).put("period",days);
        if(filter){
            check(b.path("filter").isObject() && b.path("filter").toString().length()<4096,"请检查筛选条件");
            ObjectNode q=item.putObject("filter");
            for(String s:List.of("q","type","risk","dd","ret","score","tag","co","manager","sort"))q.put(s,val(b.path("filter"),s,0,180));
            q.put("asc",b.path("filter").path("asc").asBoolean());
            int count=Math.max(0,b.path("count").asInt());
            item.put("tab",b.path("tab").asInt()==1?1:0).put("count",count);
            db.update("INSERT INTO user_saved_filter(user_id,filter_name,filter_condition,hit_count) VALUES(?,?,?,?)",user,name,item.toString(),count);
        } else {
            var ids=selected(b,4);
            item.set("ids",b.path("ids"));
            check(b.path("snapshot").isArray()&&b.path("snapshot").size()==ids.size(),"请检查对比数据");
            var snap=item.putArray("snapshot");
            for(int i=0;i<ids.size();i++){
                var one=b.path("snapshot").path(i);
                check(one.path("id").asLong()==ids.get(i),"请检查对比基金顺序");
                var x=snap.addObject().put("id",ids.get(i));
                for(String k:List.of("ret","dd","vol","score")){
                    check(one.path(k).isNumber(),"对比指标缺失");
                    x.put(k,one.path(k).decimalValue());
                }
            }
            db.update("INSERT INTO fund_compare_record(user_id,compare_dimension,fund_count,result_summary) VALUES(?,?,?,?)",user,days+" 日",ids.size(),item.toString());
            Long key=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            for(int i=0;i<ids.size();i++)db.update("INSERT INTO fund_compare_item(compare_id,fund_id,display_order) VALUES(?,?,?)",key,ids.get(i),i);
        }
    }

    @PostMapping("/history/{type}")
    @Transactional
    public ApiResponse<Void> history(@RequestHeader("Authorization") String h,@PathVariable("type")String type,@RequestBody JsonNode b){
        long u=actor(h,false);
        lock(u);
        switch(type) {
            case "filter","comparison" -> store(u,type.equals("filter"),b);
            case "recent" -> recent(u,b.path("id").asLong());
            case "import" -> {
                check(db.update("INSERT IGNORE INTO ua_research_import(user_id) VALUES(?)",u)==1,"已导入过旧版记录");
                check(b.path("filters").size()+b.path("comparisons").size()<=150 && b.path("recent").size()<=50,"一次迁移最多 150 条历史和 50 条浏览记录");
                for(var f:b.path("filters"))store(u,true,f);
                for(var c:b.path("comparisons"))store(u,false,c);
                for(var r:b.path("recent"))recent(u,r.asLong());
            }
            default -> throw new BusinessException(400,"不支持的记录类型");
        }
        return ApiResponse.ok(null);
    }
    private void recent(long u,long id) {
        check(activeFund(id),"基金已不可用");
        db.update("""
                INSERT INTO user_recent_fund_view(user_id,fund_id,source_page,view_time) VALUES(?,?,'research',NOW())
                ON DUPLICATE KEY UPDATE source_page='research',view_time=NOW()
                """,u,id);
    }
    @DeleteMapping("/history/{type}/{id}")
    @Transactional
    public ApiResponse<Void> remove(@RequestHeader("Authorization") String h,@PathVariable("type")String type,@PathVariable("id")long id){
        long u=actor(h,false);
        int count=switch(type) {
            case "filter" -> db.update("DELETE FROM user_saved_filter WHERE filter_id=? AND user_id=?",id,u);
            case "comparison" -> db.update("DELETE FROM fund_compare_record WHERE compare_id=? AND user_id=?",id,u);
            default -> 0;
        };
        check(count==1,"该记录已删除或不可访问");
        return ApiResponse.ok(null);
    }
    @PostMapping("/community/{action}")
    @Transactional
    public ApiResponse<String> community(@RequestHeader("Authorization") String h,@PathVariable("action")String action,@RequestBody JsonNode b){
        long u=actor(h,false),id=b.path("key").asLong();
        lock(u);
        if("post".equals(action)){
            String title=val(b,"title",1,70),cat=val(b,"cat",1,30);
            boolean draft=b.path("draft").asBoolean();
            String body=val(b,"body",draft?0:1,3000), labels=val(b,"labels",0,80);
            Long fund=b.path("fund").asLong()>0?b.path("fund").asLong():null;
            check(CATEGORIES.contains(cat) && (fund==null || activeFund(fund)),"分类或关联基金无效");
            if(id==0){
                db.update("""
                        INSERT INTO community_post(user_id,author_id,title,content,category,tags,related_fund_id,status)
                        VALUES(?,?,?,?,?,?,?,?)
                        """,u,u,title,body,cat,labels,fund,draft?"DRAFT":"PUBLISHED");
                id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            } else {
                check(db.update("""
                        UPDATE community_post SET title=?,content=?,category=?,tags=?,related_fund_id=?,status=?,updated_time=NOW()
                        WHERE post_id=? AND user_id=?
                        """,title,body,cat,labels,fund,draft?"DRAFT":"PUBLISHED",id,u)==1,"只能修改本人的帖子");
            }
        } else if("follow".equals(action)){
            check(id!=u && db.queryForObject("SELECT COUNT(*) FROM community_post WHERE user_id=? AND status='PUBLISHED'",Integer.class,id)>0,"请选择已发布内容的其他作者");
            if(b.path("enabled").asBoolean())db.update("INSERT IGNORE INTO community_author_follow(user_id,author_id) VALUES(?,?)",u,id);
            else db.update("DELETE FROM community_author_follow WHERE user_id=? AND author_id=?",u,id);
        } else {
            check(!db.queryForList("SELECT post_id FROM community_post WHERE post_id=? AND status='PUBLISHED' FOR UPDATE",id).isEmpty(),"帖子不可见");
            switch(action){
                case "like" -> {
                    db.update("DELETE FROM community_like WHERE user_id=? AND target_id=? AND target_type='POST'",u,id);
                    if(b.path("enabled").asBoolean())db.update("INSERT INTO community_like(user_id,target_id,target_type) VALUES(?,?,'POST')",u,id);
                    db.update("UPDATE community_post SET like_count=(SELECT COUNT(*) FROM community_like WHERE target_type='POST' AND target_id=?) WHERE post_id=?",id,id);
                }
                case "comment" -> {
                    db.update("INSERT INTO community_comment(user_id,post_id,content,status) VALUES(?,?,?,'ACTIVE')",u,id,val(b,"text",1,300));
                    db.update("UPDATE community_post SET comment_count=comment_count+1 WHERE post_id=?",id);
                }
                case "view" -> {
                    db.update("INSERT INTO community_post_view(user_id,post_id) VALUES(?,?)",u,id);
                    db.update("UPDATE community_post SET view_count=view_count+1 WHERE post_id=?",id);
                }
                default -> throw new BusinessException(400,"操作不可用");
            }
        }
        return ApiResponse.ok(String.valueOf(id));
    }

    private ObjectNode document(JsonNode b,boolean published) {
        List<Long> ids=selected(b,5);
        ObjectNode doc=json.createObjectNode().put("title",val(b,"title",published?2:0,40))
                .put("memo",val(b,"memo",published?8:0,400)).put("period",period(b));
        doc.set("ids",b.path("ids"));
        var weights=b.path("weights");
        if(weights.isArray()){
            check(weights.size()==ids.size(),"请检查权重数量");
            BigDecimal total=BigDecimal.ZERO;
            for(var w:weights){
                check(w.isNumber() && w.decimalValue().signum()>=0,"权重必须为非负数");
                total=total.add(w.decimalValue());
            }
            check(total.subtract(BigDecimal.valueOf(100)).abs().compareTo(new BigDecimal("0.0001"))<=0,"权重应合计 100%");
            doc.set("weights",weights);
        }
        if(published){
            doc.put("asof",val(b,"asof",10,10));
            doc.put("snapshot",val(b,"snapshot",20,8000));
        }
        return doc;
    }
    @PostMapping("/briefs/{action}")
    @Transactional
    public ApiResponse<Long> brief(@RequestHeader("Authorization") String h,@RequestBody JsonNode b,@PathVariable("action") String action){
        long u=actor(h,false);
        lock(u);
        var rev=db.queryForObject("SELECT COALESCE(MAX(revision),0) FROM ua_research_draft WHERE user_id=?",Long.class,u);
        if(rev!=b.path("revision").asLong())throw new BusinessException(409,"草稿已在其他窗口更新，请刷新后继续");
        if(action.equals("draft")){
            db.update("""
                    INSERT INTO ua_research_draft(user_id,document) VALUES(?,?)
                    ON DUPLICATE KEY UPDATE document=VALUES(document),revision=revision+1
                    """,u,document(b,false).toString());
            return ApiResponse.ok(rev+1);
        }
        check(action.equals("submit"),"未知操作");
        ObjectNode doc=document(b,true);
        String title=doc.path("title").asText();
        var versions=db.queryForList("SELECT document FROM ua_research_brief WHERE researcher=? AND title=? ORDER BY edition DESC",String.class,u,title);
        check(versions.isEmpty() || !parse(versions.get(0)).equals(parse(doc.toString())),"该版本已提交");
        db.update("INSERT INTO ua_research_brief(researcher,title,edition,document) VALUES(?,?,?,?)",u,title,versions.size()+1,doc.toString());
        db.update("DELETE FROM ua_research_draft WHERE user_id=?",u);
        return ApiResponse.ok(db.queryForObject("SELECT LAST_INSERT_ID()",Long.class));
    }
    @GetMapping("/review")
    public ApiResponse<List<ObjectNode>> reviewQueue(@RequestHeader("Authorization") String h) {
        actor(h,true);
        return ApiResponse.ok(reports(null));
    }
    @PostMapping("/review/{id}")
    @Transactional
    public ApiResponse<Void> review(@RequestHeader("Authorization") String h,@PathVariable("id")long id,@RequestBody JsonNode b){
        long reviewer=actor(h,true);
        String result=val(b,"result",1,10);
        check(Set.of("验收通过","需修订").contains(result),"请选择有效结论");
        if(db.update("""
                UPDATE ua_research_brief SET review_by=?,verdict=?,opinion=?,reviewed_at=NOW(3)
                WHERE id=? AND researcher<>? AND verdict IS NULL
                """,reviewer,result,val(b,"note",2,160),id,reviewer)!=1)throw new BusinessException(409,"简报已审核、不可见或无法自审");
        return ApiResponse.ok(null);
    }
}
