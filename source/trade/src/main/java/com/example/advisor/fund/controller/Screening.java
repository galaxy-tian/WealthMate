package com.example.advisor.fund.controller;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static com.example.advisor.fund.controller.TeamController.require;

/** Calculate with the same common calendar as WealthMateMarketController. */
final class Screening {
    static final String[] groups={"债券型","混合型","股票型","指数型","其他"};
    static int group(String s){
        if(s.contains("固收"))return 0;
        for(int i=0;i<4;i++)if(s.startsWith(groups[i]))return i;
        return 4;
    }
    static int number(JsonNode n,int low,int high){
        require(n.isIntegralNumber()&&n.canConvertToInt()&&n.asInt()>=low&&n.asInt()<=high,"请检查规则数值和输入范围");
        return n.asInt();
    }
    static void validate(JsonNode c){
        var w=c.path("weights");var l=c.path("limits");
        require(Set.of("稳健配置","均衡配置","成长优选","自定义").contains(c.path("name").asText()),"未知策略");
        require(w.isArray()&&w.size()==5&&l.isArray()&&l.size()==5,"规则不完整");
        int sum=0,enabled=0;
        for(var x:w)sum+=number(x,0,100);
        require(sum==100,"权重合计应为 100%");
        for(var row:l){
            require(row.isArray()&&row.size()==3,"请检查分类上限");
            enabled+=number(row.path(0),0,1);
            number(row.path(1),1,100);number(row.path(2),1,500);
        }
        require(enabled>0,"请至少允许一个类别");
        number(c.path("risk"),1,5);number(c.path("days"),1,730);
        require(number(c.path("formal"),1,100)>number(c.path("observe"),0,99),"正式入池门槛须高于观察门槛");
    }
    private static class Fund {
        long id;int type,risk;String category;
        Map<String,Double> rates=new HashMap<>();
        double[] metrics;
        Fund(long id,String s,int risk){this.id=id;this.category=s;this.type=group(s);this.risk=risk;}
        void measure(Collection<String> days){
            double v=1,peak=1,dd=0,s=0,sq=0,recent=1,up=0;int i=0;
            for(var day:days){
                double r=rates.get(day);
                v*=1+r/100;peak=Math.max(peak,v);dd=Math.max(dd,100*(1-v/peak));
                s+=r;sq+=r*r;if(i++>=189)recent*=1+r/100;if(r>0)up++;
            }
            metrics=new double[]{100*(v-1),dd,Math.sqrt(Math.max(0,(sq-s*s/252)*252/251)),100*(recent-1),100*up/252};
        }
    }
    static ObjectNode market(JdbcTemplate db,ObjectMapper mapper){
        Map<Long,Fund> funds=new TreeMap<>();
        db.query("SELECT id,fund_type,risk_level FROM ua_fund WHERE status=1",r->{
            funds.put(r.getLong(1),new Fund(r.getLong(1),r.getString(2),r.getInt(3)));
        });
        db.query("SELECT fund_id,nav_date,daily_growth_rate FROM ua_nav WHERE daily_growth_rate IS NOT NULL",r->{
            Fund f=funds.get(r.getLong(1));if(f!=null)f.rates.put(r.getString(2),r.getDouble(3));
        });
        var common=new TreeSet<String>();
        var ranked=new ArrayList<>(funds.values());
        ranked.sort(Comparator.comparingInt((Fund f)->f.rates.size()).reversed().thenComparingLong(f->f.id));
        List<Fund> ok=new ArrayList<>();
        for(var f:ranked){
            var days=new TreeSet<>(f.rates.keySet());
            if(!common.isEmpty())days.retainAll(common);
            if(days.size()>=252){ok.add(f);common=days;}
        }
        while(common.size()>252)common.pollFirst();
        for(var f:ok)f.measure(common);
        var result=mapper.createObjectNode();
        for(var f:funds.values()){
            var item=result.putObject(""+f.id).put("type",f.type).put("risk",f.risk).put("count",f.rates.size());
            if(f.metrics==null)continue;
            item.put("date",common.last()).put("start",common.first());
            item.set("values",mapper.valueToTree(f.metrics));
            var peers=ok.stream().filter(x->x.category.equals(f.category)).toList();
            String scope=f.category;
            if(peers.size()<5&&f.type!=4){
                peers=ok.stream().filter(x->x.type==f.type).toList();scope=groups[f.type];
            }
            item.put("scope",scope).put("n",peers.size());
            if(peers.size()<3)continue;
            var rank=item.putArray("rank");
            for(int i=0;i<5;i++){
                double better=0;
                for(var other:peers)if(other!=f){
                    double d=(f.metrics[i]-other.metrics[i])*(i==1||i==2?-1:1);
                    better+=d>0?1:d==0?.5:0;
                }
                rank.add((int)Math.round(100*better/(peers.size()-1)));
            }
        }
        return result;
    }
    static ObjectNode evaluate(ObjectNode market,JsonNode config,int version){
        var result=market.deepCopy();
        result.forEach(j->{
            var item=(ObjectNode)j;
            var l=config.path("limits").path(j.path("type").asInt());
            var errors=item.putArray("errors");
            if(l.path(0).asInt()==0)errors.add("类别未开放");
            if(j.path("risk").asInt()>config.path("risk").asInt())errors.add("风险等级过高");
            if(!j.has("values"))errors.add("共同净值不足 252 日");
            else {
                if(j.get("values").get(1).asDouble()>l.get(1).asInt())errors.add("最大回撤超限");
                if(j.get("values").get(2).asDouble()>l.get(2).asInt())errors.add("年化波动超限");
                if(!j.has("rank"))errors.add("同类不足 3 只");
            }
            int score=0;
            if(j.has("rank")){
                for(int i=0;i<5;i++)score+=config.get("weights").get(i).asInt()*j.get("rank").get(i).asInt();
                score=(int)Math.round(score/100.0);item.put("score",score);
            }
            item.put("version",version).put("advice",!errors.isEmpty()?"未通过":score>=config.path("formal").asInt()?"正式入池":
                score>=config.path("observe").asInt()?"重点观察":"暂不推荐");
        });
        return result;
    }
}
