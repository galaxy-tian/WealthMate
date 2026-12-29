package com.factor.interfaces.rest;

import com.factor.common.api.ApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/factors/analysis")
@Profile("jpa")
public class FactorAnalysisController {
    private final JdbcTemplate db;
    public FactorAnalysisController(JdbcTemplate db) { this.db=db; }

    private record Observation(long fund,java.math.BigDecimal value) {}
    private static final class Moments {
        int n;
        double mean,m2;
        void add(double x){
            double delta=x-mean;
            mean+=delta/++n;
            m2+=delta*(x-mean);
        }
    }

    private static Map<String,Object> section(String observed,List<Observation> values,String date,Map<Long,Double> next){
        values.sort(Comparator.comparing(Observation::value).reversed().thenComparingLong(Observation::fund));
        int topCount=(values.size()+4)/5,found=0;
        var x=new Moments();
        var y=new Moments();
        double covariance=0,topSum=0;
        for(int i=0;i<values.size();i++){
            var v=values.get(i);
            Double r=next.get(v.fund());
            if(r==null)continue;
            double a=v.value().doubleValue(),dx=a-x.mean;
            x.add(a);y.add(r);covariance+=dx*(r-y.mean);
            if(i<topCount){found++;topSum+=r;}
        }
        var row=new HashMap<String,Object>();
        row.put("observation",observed); row.put("day_key",date);
        row.put("universe",values.size());row.put("paired",y.n);
        row.put("top_count",topCount);row.put("top_observed",found);
        if(y.n>=5&&x.m2>0&&y.m2>0)row.put("ic",covariance/Math.sqrt(x.m2*y.m2));
        if(y.n==values.size()){
            row.put("top_return",topSum/topCount);
            row.put("pool_return",y.mean);
        }
        return row;
    }

    /** Form the investable groups on d. Next-day data never changes group membership. */
    @GetMapping("/performance")
    @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public ApiResponse<List<Map<String,Object>>> performance(@RequestParam(required=false) String category) {
        // Keep one factor in memory at a time. Sorting each small observation cross-section
        // avoids a disk-backed window over the entire history and a next-day join per value.
        NavigableMap<String,Map<Long,Double>> returns=new TreeMap<>();
        db.query("SELECT nav_date,fund_id,daily_growth_rate FROM ua_nav",r->{
            var day=returns.computeIfAbsent(r.getString(1),k->new HashMap<>());
            double rate=r.getDouble(3);
            if(!r.wasNull())day.put(r.getLong(2),rate);
        });
        List<Map<String,Object>> results=new ArrayList<>();
        for(var f:db.queryForList("""
            SELECT CAST(f.id AS CHAR) id,f.factor_name name,f.factor_code code,LOWER(f.factor_type) type,
                   c.name category,f.description
            FROM ua_factor f LEFT JOIN factor_category c ON c.id=f.factor_category
            WHERE f.status='ACTIVE' AND f.target_type='FUND' AND f.factor_type IN ('BASE','DERIVED') ORDER BY f.id
            """)){
            if(category!=null && !category.isBlank() && !category.equals("all") && !category.equals(f.get("category")))continue;
            var history=new TreeMap<String,List<Observation>>();
            var stats=new Moments();
            db.query("""
                SELECT value_date,target_id,factor_value FROM ua_factor_value
                WHERE factor_id=? AND target_type='FUND'
                """,r->{
                    var x=r.getBigDecimal(3);
                    stats.add(x.doubleValue());
                    history.computeIfAbsent(r.getString(1),k->new ArrayList<>()).add(new Observation(r.getLong(2),x));
                },Long.parseLong(f.get("id").toString()));
            List<Map<String,Object>> rows=new ArrayList<>();
            for(var day:history.entrySet()){
                var next=returns.higherEntry(day.getKey());
                if(next==null || !returns.containsKey(day.getKey()) || day.getValue().size()<5)continue;
                rows.add(section(day.getKey(),day.getValue(),next.getKey(),next.getValue()));
            }
            if(rows.isEmpty())continue;
            f.put("avg",round(stats.mean));
            f.put("std",round(Math.sqrt(Math.max(0,stats.m2/stats.n))));
            double sum=0,squares=0,top=1,pool=1;
            int icDays=0,returnDays=0;
            Map<String,double[]> months=new LinkedHashMap<>();
            List<Map<String,Object>> series=new ArrayList<>();
            for(var r:rows) {
                String day=r.get("day_key").toString();
                int universe=((Number)r.get("universe")).intValue(),paired=((Number)r.get("paired")).intValue();
                Map<String,Object> point=new LinkedHashMap<>();
                point.put("date",day); point.put("observationDate",r.get("observation"));
                point.put("universe",universe); point.put("sampleCount",paired);
                point.put("topCount",r.get("top_count")); point.put("topObserved",r.get("top_observed"));
                // IC only requires non-constant matched pairs. Portfolio returns require the complete
                // original universe, even on a date with zero dispersion and hence no defined IC.
                Double ic=null;
                if(r.get("ic") instanceof Number n){
                    double x=Math.max(-1,Math.min(1,n.doubleValue()));
                    sum+=x; squares+=x*x; icDays++; ic=round(x);
                }
                point.put("ic",ic);
                boolean complete=universe==paired;
                if(complete){
                    double a=1+((Number)r.get("top_return")).doubleValue()/100;
                    double b=1+((Number)r.get("pool_return")).doubleValue()/100;
                    top*=a; pool*=b; returnDays++;
                    var pair=months.computeIfAbsent(day.substring(0,7),k->new double[]{1,1});
                    pair[0]*=a; pair[1]*=b;
                }
                point.put("nav",complete?round(top):null);
                point.put("poolNav",complete?round(pool):null);
                series.add(point);
            }
            double mean=icDays==0?0:sum/icDays,sd=icDays==0?0:Math.sqrt(Math.max(0,squares/icDays-mean*mean));
            f.put("icMean",icDays==0?null:round(mean)); f.put("ir",sd>1e-10?round(mean/sd):null);
            f.put("icDays",icDays); f.put("returnDays",returnDays); f.put("incompleteDays",rows.size()-returnDays);
            f.put("excessReturn",returnDays==0?null:round(100*(top-pool))); f.put("series",series);
            f.put("monthlyWinRate",months.isEmpty()?null:round(100.0*months.values().stream().filter(x->x[0]>x[1]).count()/months.size()));
            results.add(f);
        }
        return ApiResponse.ok(results);
    }
    private double round(double n){return Math.round(n*10000)/10000.0;}

    public record Member(long id,java.math.BigDecimal weight) {}
    private final com.fasterxml.jackson.databind.ObjectMapper json=new com.fasterxml.jackson.databind.ObjectMapper();
    @GetMapping("/model")
    public ApiResponse<?> model(@RequestAttribute("actorId") long actor) throws Exception {
        var rows=db.queryForList("SELECT items FROM ua_model_pool WHERE owner_id=?",String.class,actor);
        var history=db.queryForList("SELECT result_json FROM ua_model_run WHERE owner_id=? ORDER BY created_at DESC LIMIT 1",String.class,actor);
        var data=new LinkedHashMap<String,Object>();
        data.put("items",rows.isEmpty()?List.of():json.readTree(rows.get(0)));
        if(!history.isEmpty())data.put("lastRun",json.readTree(history.get(0)));
        return ApiResponse.ok(data);
    }
    @PostMapping("/model")
    @org.springframework.transaction.annotation.Transactional
    public ApiResponse<?> saveModel(@RequestAttribute("actorId") long actor,@RequestBody List<Member> items,
                                   @RequestParam(defaultValue="false") boolean run) throws Exception {
        var ids=items.stream().map(Member::id).distinct().toList();
        if(items.size()>7 || items.size()!=ids.size()
          || items.stream().anyMatch(m->m.weight()==null || m.weight().signum()<0 || m.weight().doubleValue()>100))
            throw new com.factor.common.exception.BusinessException("请选择不超过七项且不重复的因子");
        String set=String.join(",",Collections.nCopies(ids.size(),"?"));
        if(!ids.isEmpty() && db.queryForObject("SELECT COUNT(*) FROM ua_factor f WHERE f.id IN ("+set+") AND status='ACTIVE' AND factor_type IN ('BASE','DERIVED') AND EXISTS(SELECT 1 FROM ua_factor_value v WHERE v.factor_id=f.id)",Integer.class,ids.toArray())!=ids.size())
            throw new com.factor.common.exception.BusinessException("所选因子已停用或尚未计算");
        String encoded=json.writeValueAsString(items);
        db.update("INSERT INTO ua_model_pool(owner_id,items) VALUES(?,?) ON DUPLICATE KEY UPDATE items=VALUES(items)",actor,encoded);
        if(!run)return ApiResponse.ok(true);
        if(items.stream().map(Member::weight).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add).compareTo(java.math.BigDecimal.valueOf(100))!=0
           || items.stream().anyMatch(m->m.weight().signum()==0))throw new com.factor.common.exception.BusinessException("每项权重应为正数，合计须为 100%");
        StringBuilder cases=new StringBuilder();
        List<Object> args=new ArrayList<>();
        for(var m:items){
            cases.append(" WHEN ? THEN ? ");
            args.add(m.id());args.add(m.weight());
        }
        args.addAll(ids);args.add(ids.size());
        var days=db.queryForList("""
          WITH calendar AS (SELECT d, LEAD(d) OVER(ORDER BY d) nxt FROM (SELECT DISTINCT nav_date d FROM ua_nav) k),
          graded AS (
            SELECT v.target_id fund,v.value_date d,v.factor_id,
             PERCENT_RANK() OVER (PARTITION BY v.factor_id,v.value_date ORDER BY v.factor_value) *
             CASE v.factor_id %s ELSE 0 END points
            FROM ua_factor_value v WHERE v.factor_id IN (%s)
          ),
          scores AS (
            SELECT d,fund,SUM(points) score FROM graded GROUP BY d,fund HAVING COUNT(*)=?
          ),
          ordered AS (
            SELECT d,fund,NTILE(5) OVER (PARTITION BY d ORDER BY score DESC,fund) bucket,
              COUNT(*) OVER (PARTITION BY d) universe FROM scores
          )
          SELECT CAST(c.nxt AS CHAR) dayKey,AVG(IF(o.bucket=1,n.daily_growth_rate,NULL)) topReturn,
                 AVG(n.daily_growth_rate) meanReturn, COUNT(*) sampleCount
          FROM ordered o JOIN calendar c ON o.d=c.d JOIN ua_nav n ON n.nav_date=c.nxt AND n.fund_id=o.fund
          WHERE n.daily_growth_rate IS NOT NULL AND o.universe>=5
          GROUP BY c.nxt HAVING COUNT(*)=MAX(o.universe) ORDER BY c.nxt
          """.formatted(cases,set),args.toArray());
        if(days.isEmpty())throw new com.factor.common.exception.BusinessException("缺少至少五只基金及完整次日收益的共同样本");
        double nav=1,benchmark=1;
        for(var day:days){
            nav*=1+((Number)day.get("topReturn")).doubleValue()/100;
            benchmark*=1+((Number)day.get("meanReturn")).doubleValue()/100;
            day.put("nav",round(nav));day.put("poolNav",round(benchmark));
        }
        String runId=UUID.randomUUID().toString();
        var result=Map.of("runId",runId,"series",days,"items",items,"returnPct",round((nav-1)*100),"excessPct",round((nav-benchmark)*100));
        db.update("INSERT INTO ua_model_run(id,owner_id,items,result_json) VALUES(?,?,?,?)",runId,actor,encoded,json.writeValueAsString(result));
        return ApiResponse.ok(result);
    }

    @GetMapping("/correlation")
    public ApiResponse<Map<String,Object>> correlation(@RequestParam(defaultValue="5") int topN, @RequestParam(required=false) List<Long> selected) {
        var keysIn=selected==null?List.<Long>of():selected.stream().distinct().limit(7).toList();
        var argsIn=new ArrayList<Object>(keysIn);
        String filter=keysIn.isEmpty()?"":" AND f.id IN ("+String.join(",",Collections.nCopies(keysIn.size(),"?"))+")";
        argsIn.add(keysIn.isEmpty()?Math.min(20,Math.max(1,topN)):keysIn.size());
        var ids=db.queryForList("SELECT id,factor_name FROM ua_factor f WHERE status='ACTIVE' AND EXISTS "
            +"(SELECT 1 FROM ua_factor_value v WHERE v.factor_id=f.id)"+filter+" ORDER BY id LIMIT ?",argsIn.toArray());
        List<Object> keys=ids.stream().map(r->r.get("id")).toList();
        Double[][] matrix=new Double[keys.size()][keys.size()];
        if(!keys.isEmpty()) {
            String placeholders=String.join(",",Collections.nCopies(keys.size(),"?"));
            var args=new ArrayList<>(keys);args.addAll(keys);
            var pairs=db.queryForList("""
                SELECT a.factor_id i,b.factor_id j,
                 (AVG(a.factor_value*b.factor_value)-AVG(a.factor_value)*AVG(b.factor_value)) /
                  NULLIF(STDDEV_POP(a.factor_value)*STDDEV_POP(b.factor_value),0) corr
                FROM ua_factor_value a JOIN ua_factor_value b ON a.target_id=b.target_id AND a.value_date=b.value_date
                 AND a.factor_id<=b.factor_id AND b.target_type='FUND'
                WHERE a.factor_id IN (%s) AND b.factor_id IN (%s) GROUP BY a.factor_id,b.factor_id
                """.formatted(placeholders,placeholders),args.toArray());
            for(var p:pairs) if(p.get("corr")!=null){
                int i=keys.indexOf(p.get("i")),j=keys.indexOf(p.get("j"));
                matrix[i][j]=matrix[j][i]=round(((Number)p.get("corr")).doubleValue());
            }
        }
        return ApiResponse.ok(Map.of("factors",ids.stream().map(r->r.get("factor_name")).toList(),"matrix",matrix));
    }
}
