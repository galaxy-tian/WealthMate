package com.unified.flow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import static com.unified.flow.FlowBook.*;

/** Replicates an allow-listed projection, never a product, user, order, or approval command. */
public final class LanProgress {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final String channel;
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final Map<String,String> LABELS=Map.ofEntries(
        Map.entry("RECEIVED","交易组已接收"),Map.entry("STRATEGY","策略已创建"),Map.entry("TESTED","回测完成"),
        Map.entry("DRAFT","产品草稿"),Map.entry("SUBMITTED","待复核"),Map.entry("APPROVED","待上架"),
        Map.entry("REJECTED","已驳回"),Map.entry("LISTED","已上架"),Map.entry("SUSPENDED","暂停中"),
        Map.entry("OFFLINE","已下架"),Map.entry("TERMINATED","已终止"));
    LanProgress(JdbcTemplate db,TransactionTemplate tx,String channel){this.db=db;this.tx=tx;this.channel=channel;}
    record Snapshot(String stage,BigDecimal profit,BigDecimal drawdown) {}
    record Update(String digest,long revision,Snapshot value) {}
    public record Feedback(String label,BigDecimal profit,BigDecimal drawdown,String updated) {}
    public record Summary(String digest,int analyses,int strategies,int listed,String label,String updated) {}

    void register(String digest){
        db.update("INSERT INTO ua_lan_receipt(channel,digest) VALUES(?,?) ON DUPLICATE KEY UPDATE digest=digest",channel,digest);
    }
    private record Row(String id,long rev,long ack,String previous,Snapshot now) {}
    // Sample only committed local business state. A lost response leaves the same revision eligible for retry.
    List<Update> changes(){
        List<Row> rows=db.query("""
            SELECT r.digest,r.revision,r.acknowledged,r.projection,
              COALESCE(p.status,IF(h.backtest_id IS NOT NULL,'TESTED',IF(h.strategy_id IS NOT NULL,'STRATEGY','RECEIVED'))),
              b.cumulative_return,ABS(b.max_drawdown)
            FROM ua_lan_receipt r JOIN ua_handoff h ON h.digest=r.digest
            LEFT JOIN portfolio_product p ON p.id=h.product_id
            LEFT JOIN strategy_backtest_result b ON b.backtest_id=h.backtest_id WHERE r.channel=?
            """,(r,n)->new Row(r.getString(1),r.getLong(2),r.getLong(3),r.getString(4),
            new Snapshot(r.getString(5),r.getBigDecimal(6),r.getBigDecimal(7))),channel);
        List<Update> todo=new ArrayList<>();
        for(Row row:rows){
            String value=encode(row.now);long rev=row.rev;
            if(!value.equals(row.previous)){
                int updated=db.update("UPDATE ua_lan_receipt SET revision=revision+1,projection=? WHERE channel=? AND digest=? AND revision=?",
                        value,channel,row.id,rev);
                if(updated!=1)continue;
                rev++;
            }
            if(rev>row.ack)todo.add(new Update(row.id,rev,row.now));
        }
        return todo;
    }
    void acknowledge(Update u){
        db.update("UPDATE ua_lan_receipt SET acknowledged=? WHERE channel=? AND digest=? AND revision=?",u.revision,channel,u.digest,u.revision);
    }
    // Only the trade peer may report on an actual outbound plan. Lock the plan to serialize retries.
    void accept(String payload){
        Update u;
        try{u=JSON.readValue(payload,Update.class);}catch(Exception e){throw new Invalid("进度格式错误");}
        check(u!=null && u.digest!=null && u.digest.matches("[a-f0-9]{64}") && u.revision>0 && u.value!=null,"进度版本无效");
        Snapshot s=u.value;
        check(s.stage!=null && LABELS.containsKey(s.stage),"进度阶段无效");
        if(s.stage.equals("RECEIVED")||s.stage.equals("STRATEGY"))check(s.profit==null&&s.drawdown==null,"回测前不能报告收益");
        else check(s.profit!=null&&s.drawdown!=null&&s.profit.scale()<=8&&s.drawdown.scale()<=8&&
                s.profit.compareTo(BigDecimal.ONE.negate())>=0&&s.profit.compareTo(BigDecimal.valueOf(1000000))<0&&
                s.drawdown.signum()>=0&&s.drawdown.compareTo(BigDecimal.ONE)<=0,"回测指标无效");
        tx.executeWithoutResult(status->{
            check(!db.queryForList("SELECT seq FROM ua_lan_transfer WHERE channel=? AND kind='SIGNAL' AND digest=? FOR UPDATE",Long.class,channel,u.digest).isEmpty(),"未提交过该版本");
            var current=db.queryForList("SELECT revision FROM ua_lan_feedback WHERE channel=? AND digest=? FOR UPDATE",Long.class,channel,u.digest);
            if(current.isEmpty())db.update("INSERT INTO ua_lan_feedback(channel,digest,revision,stage,profit,drawdown) VALUES(?,?,?,?,?,?)",
                    channel,u.digest,u.revision,s.stage,s.profit,s.drawdown);
            else if(current.get(0)<u.revision)db.update("UPDATE ua_lan_feedback SET revision=?,stage=?,profit=?,drawdown=?,updated_at=NOW(6) WHERE channel=? AND digest=?",
                    u.revision,s.stage,s.profit,s.drawdown,channel,u.digest);
            else check(current.get(0)==u.revision,"该进度已过期");
        });
    }
    Map<String,Feedback> feedback(){
        Map<String,Feedback> out=new HashMap<>();
        db.query("SELECT digest,stage,profit,drawdown,DATE_FORMAT(updated_at,'%Y-%m-%d %H:%i:%s') FROM ua_lan_feedback WHERE channel=?",
            r->{out.put(r.getString(1),new Feedback(LABELS.get(r.getString(2)),r.getBigDecimal(3),r.getBigDecimal(4),r.getString(5)));},channel);
        return out;
    }
    List<Summary> summaries(){
        return db.query("""
            SELECT m.digest,COUNT(o.seq),COUNT(CASE WHEN f.stage<>'RECEIVED' THEN 1 END),COUNT(CASE WHEN f.stage='LISTED' THEN 1 END),
                IF(h.digest IS NULL,'已送达交接中心',IF(COUNT(o.seq)=0,'因子组已接收','已提交方案')),
                DATE_FORMAT(GREATEST(m.queued_at,IFNULL(h.received_at,m.queued_at),IFNULL(MAX(o.queued_at),m.queued_at),
                    IFNULL(MAX(f.updated_at),m.queued_at)),'%Y-%m-%d %H:%i:%s'),
                SUBSTRING_INDEX(GROUP_CONCAT(f.stage ORDER BY f.updated_at DESC),',',1)
            FROM ua_lan_transfer m LEFT JOIN ua_handoff h ON h.digest=m.digest
            LEFT JOIN ua_handoff s ON s.parent_digest=h.digest
            LEFT JOIN ua_lan_transfer o ON o.channel=m.channel AND o.kind='SIGNAL' AND o.digest=s.digest
            LEFT JOIN ua_lan_feedback f ON f.channel=o.channel AND f.digest=o.digest
            WHERE m.channel=? AND m.kind='RESEARCH' GROUP BY m.seq,h.digest,h.received_at
            """,(r,n)->new Summary(r.getString(1),r.getInt(2),r.getInt(3),r.getInt(4),
                r.getString(7)==null?r.getString(5):LABELS.get(r.getString(7)),r.getString(6)),channel);
    }
    Map<String,Summary> cached(long owner){
        Map<String,Summary> out=new HashMap<>();
        db.query("""
            SELECT p.summary FROM ua_lan_progress p JOIN ua_lan_transfer m ON m.channel=p.channel AND m.digest=p.digest
            WHERE p.channel=? AND m.kind='OUTBOX' AND m.owner_id=?
            """,r->{try{Summary s=JSON.readValue(r.getString(1),Summary.class);out.put(s.digest,s);}
            catch(java.io.IOException e){throw new Invalid("本机进度记录格式有误");}},channel,owner);
        return out;
    }
    void cache(long owner,Summary[] snapshots){
        for(Summary s:snapshots){
            check(s!=null && s.digest!=null && s.digest.matches("[a-f0-9]{64}") && s.analyses>=s.strategies && s.strategies>=s.listed && s.listed>=0
                    && s.label!=null && s.label.length()<32 && s.updated!=null && s.updated.length()==19,"无效进度");
            String value=encode(s);
            db.update("""
                INSERT INTO ua_lan_progress(channel,digest,summary)
                SELECT channel,digest,? FROM ua_lan_transfer WHERE channel=? AND kind='OUTBOX' AND owner_id=? AND digest=?
                ON DUPLICATE KEY UPDATE summary=?
                """,value,channel,owner,s.digest,value);
        }
    }
}
