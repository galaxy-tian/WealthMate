package com.unified.flow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import static com.unified.flow.FlowBook.*;

/** Small, bounded weighted trees only. Definitions are data, not SQL or expressions. */
final class WeightedRecipe {
    private final JdbcTemplate db;
    private static final Set<String> SEED_DERIVED=Set.of("RET_FAST","RET_MID","RET_LONG","RISK_PRESS","RET_TACT","RET_ANCHOR","RISK_TAIL","RET_CORE");
    private static final Set<String> SEED_STYLE=Set.of("STYLE_GROW","STYLE_DEF","STYLE_TACT","STYLE_CORE","STYLE_BAR","STYLE_STEADY","STYLE_MULTI","STYLE_LOSS");
    WeightedRecipe(JdbcTemplate db){this.db=db;}
    private static boolean portable(Factor f){
        if(f==null || f.code()==null || f.kind()==null || f.version()<1)return false;
        if(!Set.of("DERIVED","STYLE").contains(f.kind()))return false;
        if(f.code().matches(f.kind()+"_[0-9a-f]{32}"))return "加权值".equals(f.unit());
        boolean derived="DERIVED".equals(f.kind());
        return f.version()>1 && (derived?SEED_DERIVED:SEED_STYLE).contains(f.code()) &&
            ("%".equals(f.unit()) || "分".equals(f.unit()));
    }
    List<Definition> capture(Factor root){
        if(!portable(root))return null;
        Map<String,Definition> definitions=new LinkedHashMap<>();
        capture(root,definitions);
        return List.copyOf(definitions.values());
    }
    private void capture(Factor f,Map<String,Definition> definitions){
        if(definitions.containsKey(f.code()))return;
        var parts=db.query("""
            SELECT a.factor_code,a.factor_name,a.factor_type,a.value_unit,a.version,c.weight
            FROM ua_factor p JOIN ua_component c ON c.parent_id=p.id JOIN ua_factor a ON a.id=c.child_id
            WHERE p.factor_code=? AND p.source_type='CUSTOM' ORDER BY c.sort_no,a.factor_code
            """,(r,n)->new Component(new Factor(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getInt(5)),
                    r.getBigDecimal(6).stripTrailingZeros().toPlainString()),f.code());
        check(!parts.isEmpty()&&parts.size()<=64 && definitions.size()<65,"请核对加权因子的成分数量");
        definitions.put(f.code(),new Definition(f,parts));
        if(f.kind().equals("STYLE"))for(var part:parts)if(portable(part.factor()))capture(part.factor(),definitions);
    }
    Map<String,BigDecimal> compute(Signal s,Basket basket,LocalDate date,List<Factor> local){
        var defs=s.definitions();
        check(!defs.isEmpty() && defs.size()<=65 && portable(s.factor()),"仅支持自建衍生、风格加权方案");
        Map<String,Definition> index=new HashMap<>();
        for(var d:defs){
            check(d!=null && portable(d.factor()) && d.components()!=null && !d.components().isEmpty() && d.components().size()<=64 &&
                index.put(d.factor().code(),d)==null,"加权因子定义重复或无效");
            checkName(d.factor().name());
        }
        Map<String,Map<String,BigDecimal>> memo=new HashMap<>();
        var values=evaluate(s.factor(),basket,date,local,index,memo);
        check(index.isEmpty(),"存在未使用的加权定义");
        return values;
    }
    private Map<String,BigDecimal> evaluate(Factor factor,Basket basket,LocalDate date,List<Factor> local,
                    Map<String,Definition> remaining,Map<String,Map<String,BigDecimal>> memo){
        String code=factor.code();
        if(!portable(factor)){
            check(local.contains(factor),"本机缺少同版本成分因子，请核对快照");
            return memo.computeIfAbsent(code,key->{
                Map<String,BigDecimal> series=new HashMap<>();
                db.query("""
                    SELECT f.fund_code,v.factor_value FROM ua_factor_value v JOIN ua_factor a ON a.id=v.factor_id
                    JOIN ua_fund f ON f.id=v.target_id WHERE a.factor_code=? AND v.value_date=?
                    """,r->{series.put(r.getString(1),r.getBigDecimal(2));},key,date);
                return series;
            });
        }
        Definition d=remaining.remove(code);
        check(d!=null && factor.equals(d.factor()),"缺少对应版本的加权定义");
        Map<String,BigDecimal> values=new HashMap<>();
        String expected=factor.kind().equals("STYLE")?"DERIVED":"BASE";
        Set<String> seen=new HashSet<>();BigDecimal sum=BigDecimal.ZERO;
        for(var part:d.components()){
            check(part!=null && part.factor()!=null && expected.equals(part.factor().kind()) && part.factor().code()!=null &&
                    seen.add(part.factor().code()) && part.weight()!=null && part.weight().matches("[0-9]{1,3}(\\.[0-9]{1,8})?"),"加权成分或层级错误");
            BigDecimal weight=new BigDecimal(part.weight());
            check(weight.signum()>0,"成分权重须为正数");sum=sum.add(weight);
            var child=evaluate(part.factor(),basket,date,local,remaining,memo);
            for(var item:basket.items()){
                BigDecimal raw=child.get(item.code());check(raw!=null,"成分没有覆盖全部基金的当日因子值");
                values.merge(item.code(),raw.multiply(weight),BigDecimal::add);
            }
        }
        check(sum.compareTo(BigDecimal.valueOf(100))==0,"成分权重合计应为100%");
        values.replaceAll((key,value)->value.movePointLeft(2).setScale(8,RoundingMode.HALF_UP));
        return values;
    }
}
