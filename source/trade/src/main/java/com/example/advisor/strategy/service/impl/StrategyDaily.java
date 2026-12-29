package com.example.advisor.strategy.service.impl;

import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/** Day-close model NAV. It has no client cash flows and never splices in a backtest. */
public final class StrategyDaily {
    private StrategyDaily(){}
    private record Point(LocalDate day,BigDecimal nav){}
    private record Part(String code,BigDecimal weight,BigDecimal now,BigDecimal previous){}
    public record Metrics(BigDecimal annual,BigDecimal volatility,BigDecimal drawdown,BigDecimal sharpe){}
    private static BigDecimal rounded(double v){
        return Double.isFinite(v)?BigDecimal.valueOf(v).setScale(6,RoundingMode.HALF_UP):null;
    }

    static Metrics metrics(JdbcTemplate db,long strategy){
        var nav=db.query("""
            SELECT nav_value FROM strategy_performance WHERE strategy_id=? ORDER BY performance_date DESC LIMIT 253
            """,(r,n)->r.getDouble(1),strategy);
        int periods=nav.size()-1;
        if(periods<1 || nav.stream().anyMatch(x->x<=0))return new Metrics(null,null,null,null);
        double high=nav.get(periods),max=0,mean=0,m2=0;
        for(int i=periods-1;i>=0;i--){
            high=Math.max(high,nav.get(i));
            max=Math.max(max,1-nav.get(i)/high);
            double change=nav.get(i)/nav.get(i+1)-1;
            double delta=change-mean;
            mean+=delta/(periods-i);
            m2+=delta*(change-mean);
        }
        // Require a month of observations before annualizing, with zero risk-free rate.
        if(periods<21)return new Metrics(null,null,rounded(max),null);
        double volatility=Math.sqrt(252*m2/(periods-1));
        return new Metrics(rounded(Math.pow(nav.get(0)/nav.get(periods),252.0/periods)-1),
            rounded(volatility),rounded(max),volatility>1e-8?rounded(252*mean/volatility):null);
    }

    public static void close(JdbcTemplate db,LocalDate date,long run,List<String> issues){
        for(long id:db.queryForList("SELECT id FROM strategy WHERE status='ACTIVE' ORDER BY id FOR UPDATE",Long.class)){
            String warning="策略 "+id+" · ";
            var points=db.query("""
                SELECT performance_date,nav_value FROM strategy_performance WHERE strategy_id=?
                ORDER BY performance_date DESC LIMIT 2
                """,(r,n)->new Point(r.getObject(1,LocalDate.class),r.getBigDecimal(2)),id);
            if(!points.isEmpty() && points.get(0).day.isAfter(date)){
                issues.add(warning+"已有后续净值，未覆盖历史");continue;
            }
            // Always price a rerun against the preceding day, never against its own output.
            Point base=points.stream().filter(p->p.day.isBefore(date)).findFirst().orElse(null);
            var parts=db.query("""
                SELECT f.fund_code,h.target_weight,n.nav,o.nav FROM strategy_holding h
                JOIN ua_fund f ON f.id=h.fund_id
                LEFT JOIN ua_nav n ON n.fund_id=f.id AND n.nav_date=?
                LEFT JOIN ua_nav o ON o.fund_id=f.id AND o.nav_date=?
                WHERE h.strategy_id=? AND h.target_weight>0 ORDER BY f.fund_code
                """,(r,n)->new Part(r.getString(1),r.getBigDecimal(2),r.getBigDecimal(3),r.getBigDecimal(4)),
                date,base==null?date:base.day,id);
            BigDecimal sum=parts.stream().map(Part::weight).reduce(BigDecimal.ZERO,BigDecimal::add);
            if(sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.0001"))>0){
                issues.add(warning+"持仓目标权重不完整");continue;
            }
            BigDecimal gain=BigDecimal.ZERO;
            boolean missing=false;
            for(var p:parts){
                if(p.now==null||p.previous==null||p.now.signum()<=0||p.previous.signum()<=0){
                    issues.add(warning+p.code+" 缺少可比净值");missing=true;break;
                }
                var growth=p.now.divide(p.previous,14,RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
                gain=gain.add(p.weight.multiply(growth));
            }
            if(missing)continue;
            var ret=gain.divide(sum,12,RoundingMode.HALF_UP);
            var price=base==null?(points.isEmpty()?BigDecimal.ONE:points.get(0).nav)
                    :base.nav.multiply(ret.add(BigDecimal.ONE)).setScale(6,RoundingMode.HALF_UP);
            var first=points.isEmpty()?price:db.queryForObject("""
                SELECT nav_value FROM strategy_performance WHERE strategy_id=? ORDER BY performance_date LIMIT 1
                """,BigDecimal.class,id);
            if(price.signum()<=0||first==null||first.signum()<=0){issues.add(warning+"基期净值无效");continue;}
            db.update("""
                INSERT INTO strategy_performance(strategy_id,performance_date,nav_value,daily_return,cumulative_return)
                VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE nav_value=VALUES(nav_value),
                    daily_return=VALUES(daily_return),cumulative_return=VALUES(cumulative_return)
                """,id,date,price,base==null?null:ret,price.divide(first,12,RoundingMode.HALF_UP).subtract(BigDecimal.ONE));
            var m=metrics(db,id);
            db.update("""
                INSERT INTO strategy_risk_metric(strategy_id,calculation_date,annual_return,annual_volatility,max_drawdown,sharpe_ratio,calmar_ratio)
                VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE annual_return=VALUES(annual_return),annual_volatility=VALUES(annual_volatility),
                    max_drawdown=VALUES(max_drawdown),sharpe_ratio=VALUES(sharpe_ratio),calmar_ratio=VALUES(calmar_ratio),sortino_ratio=NULL
                """,id,date,m.annual,m.volatility,m.drawdown,m.sharpe,
                m.annual!=null && m.drawdown.signum()>0 ? m.annual.divide(m.drawdown,6,RoundingMode.HALF_UP):null);
            db.update("""
                INSERT INTO wm_close_strategy(run_id,strategy_id,strategy_version,nav_date,base_date,nav)
                SELECT ?,id,version,?,?,? FROM strategy WHERE id=?
                """,run,date,base==null?null:base.day,price,id);
        }
    }
}
