package com.unified.flow;

import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import java.math.*;
import java.time.LocalDate;

/**
 * Identical in the trade and factor servers. The caller owns the transaction:
 * the imported NAV, every affected factor and the receipt commit together.
 */
public final class NavFactorCalculator {
    private final JdbcTemplate db;
    public NavFactorCalculator(JdbcTemplate db) { this.db=db; }

    /** All publication, recalculation and NAV ingestion paths take this system row first. */
    public static void lock(JdbcTemplate db) {
        db.queryForObject("SELECT id FROM ua_factor WHERE factor_code='RET_5' FOR UPDATE", Long.class);
    }

    private static double clip(double n){return Math.max(0,Math.min(100,n));}
    public static Map<String,Double> metrics(List<Double> rates, double nav) {
        Map<String,Double> out=new HashMap<>();
        out.put("NAV",nav);
        int n=rates.size();
        out.put("DAILY_RETURN",rates.get(n-1));
        for(int w:new int[]{5,21,63,126,252}){
            if(n<w)continue;
            double value=1,peak=1,dd=0,sum=0;
            for(int i=n-w;i<n;i++){
                double r=rates.get(i);
                value*=1+r/100;
                peak=Math.max(value,peak);
                dd=Math.max(dd,1-value/peak);
                sum+=r;
            }
            out.put("RET_"+w,(value-1)*100);
            if(w==63)out.put("MOMENTUM",clip(50+200*(value-1)));
            if(w==252){
                // Two passes avoid cancellation when every return is the same non-zero value.
                double ss=0;
                for(int i=n-w;i<n;i++){ double delta=rates.get(i)-sum/w; ss+=delta*delta; }
                double sd=Math.sqrt(ss/(w-1)),vol=sd*Math.sqrt(w);
                out.put("VOL_252",vol);
                out.put("MDD_252",100*dd);
                if(sd>1e-10)out.put("SHARPE_252",sum/w*Math.sqrt(w)/sd);
                out.put("STABILITY",clip(100-2*vol-dd*100));
                out.put("BALANCED",(out.get("STABILITY")+out.get("MOMENTUM"))/2);
            }
        }
        return out;
    }

    private record Component(long child,BigDecimal weight) {}
    private record Rule(long id,String method,List<Component> components) {
        BigDecimal calculate(Map<String,Double> metrics,Map<Long,BigDecimal> observed) {
            if(method!=null) {
                Double result=metrics.get(method);
                if(result!=null && !Double.isFinite(result))throw new ArithmeticException("净值计算超出范围");
                return result==null?null:BigDecimal.valueOf(result).setScale(8,RoundingMode.HALF_UP);
            }
            // Match UnifiedFactorService's DECIMAL weighted publication, including rounding at each level.
            if(components.isEmpty())return null;
            BigDecimal sum=BigDecimal.ZERO;
            for(var part:components){
                var value=observed.get(part.child());
                if(value==null)return null;
                sum=sum.add(value.multiply(part.weight()));
            }
            return sum.movePointLeft(2).setScale(8,RoundingMode.HALF_UP);
        }
    }
    private List<Rule> rules(){
        Map<Long,List<Component>> children=new HashMap<>();
        db.query("SELECT parent_id,child_id,weight FROM ua_component ORDER BY parent_id,sort_no",r->{
            children.computeIfAbsent(r.getLong(1),key->new ArrayList<>()).add(new Component(r.getLong(2),r.getBigDecimal(3)));
        });
        return db.query("""
            SELECT id,CASE WHEN source_type<>'CUSTOM' THEN factor_code
                           WHEN factor_type='BASE' THEN formula END method
            FROM ua_factor WHERE status='ACTIVE' AND data_source<>'METADATA_ONLY'
            ORDER BY FIELD(factor_type,'BASE','DERIVED','STYLE'),id
            """,(rs,i)->new Rule(rs.getLong(1),rs.getString(2),children.getOrDefault(rs.getLong(1),List.of())));
    }

    public int custom(String id,String method,String batch){
        return calculate(List.of(new Rule(Long.parseLong(id),method,List.of())),batch,null);
    }

    /** null scope = manual repair of ALL observations, including older publications. */
    public int rebuild(String batch,long actor,String navBatch,Map<Long,Set<LocalDate>> scope) {
        var rules=rules();
        int written=calculate(rules,batch,scope);
        db.update("""
            INSERT INTO ua_factor_run(batch_no,actor_id,nav_batch,latest_day,state,finished_at)
            SELECT ?,?,?,MAX(nav_date),'SUCCESS',NOW(6) FROM ua_nav
            ON DUPLICATE KEY UPDATE state='SUCCESS',finished_at=NOW(6),nav_batch=VALUES(nav_batch),latest_day=VALUES(latest_day)
            """,batch,actor,navBatch);
        db.update("""
            INSERT INTO ua_factor_job(batch_no,factor_id,factor_code,actor_id,action_type,factor_version,value_count,latest_date)
            SELECT ?,f.id,f.factor_code,?,?,f.version,COUNT(v.id),MAX(v.value_date)
            FROM ua_factor f LEFT JOIN ua_factor_value v ON v.factor_id=f.id
            WHERE f.status='ACTIVE' AND f.data_source<>'METADATA_ONLY' GROUP BY f.id
            """,batch,actor,scope==null?"RECOMPUTE":"NAV_SYNC");
        db.update("""
            INSERT INTO derived_factor_calculation(derived_factor_id,calculation_date,calculation_status,total_fund_count,
                success_count,failure_count,started_at,finished_at,operator_name)
            SELECT j.factor_id,j.latest_date,'SUCCESS',COUNT(*),COUNT(*),0,NOW(),NOW(),u.username
            FROM ua_factor_job j JOIN ua_factor f ON f.id=j.factor_id AND f.factor_type='DERIVED'
            JOIN ua_user u ON u.id=j.actor_id
            JOIN ua_factor_value v ON v.factor_id=j.factor_id AND v.value_date=j.latest_date
            WHERE j.batch_no=? GROUP BY j.factor_id,j.latest_date,u.username
            """,batch);
        return written;
    }

    private record Quote(LocalDate day,double nav,Double rate){}
    private record Key(LocalDate day,long factor){}
    private record Prior(long id,BigDecimal value){}
    private int calculate(List<Rule> rules,String batch,Map<Long,Set<LocalDate>> scope){
        var updates=new ArrayList<Object>();
        var removals=new ArrayList<Long>();
        int valid=0;
        // A single newly registered custom factor should not scan every other definition.
        String priorFilter=rules.size()==1?" AND factor_id="+rules.get(0).id():"";
        Collection<Long> funds=scope==null?db.queryForList("SELECT DISTINCT fund_id FROM ua_nav ORDER BY fund_id",Long.class)
                                         :new TreeSet<>(scope.keySet());
        for(long fund:funds) {
            var prices=db.query("SELECT nav_date,nav,daily_growth_rate FROM ua_nav WHERE fund_id=? ORDER BY nav_date",
                (rs,i)->new Quote(rs.getDate(1).toLocalDate(),rs.getDouble(2),rs.getObject(3)==null?null:rs.getDouble(3)),fund);
            var days=scope==null?null:scope.get(fund);
            if(days!=null && days.isEmpty())continue;
            if(prices.isEmpty())continue;
            LocalDate start=days==null?prices.get(0).day():Collections.min(days);
            // Load only the affected fund and period. Bound memory independently of the number of funds.
            var old=new HashMap<Key,Prior>();
            db.query("""
                SELECT id,value_date,factor_id,factor_value FROM ua_factor_value
                WHERE target_id=? AND value_date>=?
                """+priorFilter,rs->{old.put(new Key(rs.getDate(2).toLocalDate(),rs.getLong(3)),
                                   new Prior(rs.getLong(1),rs.getBigDecimal(4)));},
                fund,start);
            var rates=new ArrayList<Double>();
            int remaining=0;
            for(Quote quote:prices){
                if(quote.rate()!=null)rates.add(quote.rate());
                // A changed observation can affect the following 251 valid dates. Overlapping windows merge.
                if(days!=null){
                    if(days.contains(quote.day()))remaining=252;
                    if(remaining==0)continue;
                    if(quote.rate()!=null)remaining--;
                }
                var computed=quote.rate()==null?Map.of("NAV",quote.nav()):metrics(rates,quote.nav());
                Map<Long,BigDecimal> current=new HashMap<>();
                for(Rule rule:rules){
                    var prior=old.get(new Key(quote.day(),rule.id()));
                    var value=rule.calculate(computed,current);
                    if(value==null){
                        if(prior!=null)removals.add(prior.id());
                    }else{
                        valid++;
                        current.put(rule.id(),value);
                        if(prior==null || value.compareTo(prior.value())!=0)
                            Collections.addAll(updates,rule.id(),fund,quote.day(),value,batch);
                    }
                    if(updates.size()>=2500 || removals.size()>=500)flush(updates,removals);
                }
            }
        }
        flush(updates,removals);
        return valid;
    }
    private void flush(List<Object> values,List<Long> obsolete){
        if(!obsolete.isEmpty()){
            String in="("+String.join(",",Collections.nCopies(obsolete.size(),"?"))+")";
            db.update("DELETE FROM derived_factor_result_detail WHERE result_id IN "+in,obsolete.toArray());
            db.update("DELETE FROM ua_factor_value WHERE id IN "+in,obsolete.toArray());
            obsolete.clear();
        }
        if(values.isEmpty())return;
        String args=String.join(",",Collections.nCopies(values.size()/5,"(?,?,?,?,?)"));
        db.update("INSERT INTO ua_factor_value(factor_id,target_id,value_date,factor_value,source_batch) VALUES "+args
            +" ON DUPLICATE KEY UPDATE factor_value=VALUES(factor_value),source_batch=VALUES(source_batch),created_at=NOW()",values.toArray());
        values.clear();
    }
}
