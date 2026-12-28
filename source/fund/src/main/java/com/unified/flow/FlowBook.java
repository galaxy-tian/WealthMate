package com.unified.flow;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.*;

/** Same wire contract in each independent build. No database IDs or account data cross the boundary. */
public final class FlowBook {
    public static final String RESEARCH = "RESEARCH", SIGNAL = "SIGNAL";
    private static final String VERSION = "UA-HANDOFF-v1", RELEASE = "CN-NAV-20261216-v2";
    private static final int WHOLE = 1_000_000, CAP = 300_000;
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
    private final JdbcTemplate db;
    public FlowBook(JdbcTemplate db) { this.db = db; }

    public record Item(String code, int ppm) {}
    public record Source(long portfolioId,long revision,long publisher,String reference,String navBatch) {}
    public record Basket(String name, List<Item> items,
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        Source source) {
        public Basket(String name,List<Item> items) { this(name,items,null); }
    }
    public record Factor(String code, String name, String kind, String unit, int version) {}
    public record Grade(String code, String value, int score, int ppm) {}
    public record Component(Factor factor,String weight) {}
    public record Definition(Factor factor,List<Component> components) {}
    public record Signal(Factor factor, String direction, String asOf, String start, String end, List<Grade> grades,
                         @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
                         List<Definition> definitions,
                         @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
                         String navFingerprint) {}
    public record Body(String version, String release, String stage, Basket basket, Signal signal) {}
    public record Packet(String digest, Body body) {}
    public record Fund(long id, String name, int risk, String asset) {}
    public record Entry(Packet packet, String received, String operator, String origin, Long strategyId,
                        Long backtestId, Long productId, String productStatus, String productName,
                        BigDecimal profit, BigDecimal drawdown) {}
    public record Upload(String file) {}
    public static class Invalid extends IllegalArgumentException { public Invalid(String m){ super(m); } }
    public static void check(boolean ok, String message) { if (!ok) throw new Invalid(message); }
    public static void checkName(String text) {
        check(text != null && !text.isBlank() && text.length() <= 100 && text.equals(text.strip())
                && text.chars().noneMatch(Character::isISOControl) && !text.matches(".*\\x{6f14}\\x{793a}.*"), "请使用 1 至 100 字的有效业务名称");
    }
    static String encode(Object value) {
        try { return JSON.writeValueAsString(value); }
        catch (Exception ex) { throw new IllegalStateException("生成交接文件失败", ex); }
    }
    public static Packet decode(String file) {
        check(file != null && file.length() <= 65536, "文件为空或超过 64 KB");
        try { return JSON.readValue(file, Packet.class); }
        catch (Exception ex) { throw new Invalid("交接文件格式错误，请重新导出 JSON 文件"); }
    }
    private static Packet seal(Basket basket, Signal signal) {
        Source src=basket.source();
        Body body = new Body(src==null?VERSION:"UA-HANDOFF-v2",src==null?RELEASE:src.navBatch(), signal == null ? RESEARCH : SIGNAL, basket, signal);
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            return new Packet(HexFormat.of().formatHex(sha.digest(encode(body).getBytes(java.nio.charset.StandardCharsets.UTF_8))), body);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    public static String assetClass(String type) {
        return type == null ? "OTHER" : type.contains("商品") ? "COMMODITY" :
                    type.contains("海外") || type.contains("QDII") ? "OVERSEAS" :
                    type.contains("债券") || type.contains("固收") ? "FIXED_INCOME" :
                    type.contains("股票") || type.contains("偏股") ? "EQUITY" : "OTHER";
    }
    public Map<String,Fund> universe() {
        Map<String,Fund> funds = new LinkedHashMap<>();
        db.query("SELECT id,fund_code,fund_name,risk_level,fund_type FROM ua_fund WHERE status=1 ORDER BY fund_code", r -> {
            String type = r.getString(5);
            String asset = assetClass(type);
            funds.put(r.getString(2), new Fund(r.getLong(1),r.getString(3),r.getInt(4),asset));
        });
        return funds;
    }
    private void validate(Basket basket) {
        check(basket != null && basket.items != null && basket.items.size() >= 4 && basket.items.size() <= 68,
                "请配置 4 至 68 只基金，策略单只权重上限为 30%");
        checkName(basket.name);
        var funds = universe();
        int total = 0;
        String last = "";
        for (Item i : basket.items) {
            check(i != null && i.code != null && i.code.matches("[0-9]{6}") && i.code.compareTo(last)>0 && funds.containsKey(i.code),
                    "基金代码重复、排序错误，或本机缺少可用基金");
            check(i.ppm > 0 && i.ppm <= WHOLE, "请先在研究池为每只基金设置正权重");
            last = i.code;
            total += i.ppm;
        }
        check(total == WHOLE, "请先在研究池将组合权重调至 100%");
    }
    public Packet publish(long portfolioId, long actor) { return publish(portfolioId,actor,null); }
    public Packet publish(long portfolioId,long actor,Source source) {
        var names = db.queryForList("SELECT name FROM ua_portfolio WHERE id=? AND owner_id=? FOR UPDATE",String.class,portfolioId,actor);
        check(!names.isEmpty(), "只能提交本人创建的研究组合");
        var items = db.query("""
                SELECT f.fund_code,i.weight FROM ua_portfolio_item i JOIN ua_fund f ON f.id=i.fund_id
                WHERE i.portfolio_id=? ORDER BY f.fund_code FOR UPDATE
                """, (r,n) -> {
            BigDecimal w = r.getBigDecimal(2);
            check(w != null && w.stripTrailingZeros().scale() <= 4, "请先编辑权重，百分比最多保留四位小数");
            return new Item(r.getString(1), w.movePointRight(4).intValueExact());
        },portfolioId);
        Basket basket = new Basket(names.get(0).strip(),items,source);
        validate(basket);
        return save(seal(basket,null),actor,"LOCAL");
    }
    public List<Factor> factors() {
        return db.query("""
                SELECT factor_code,factor_name,factor_type,value_unit,version FROM ua_factor f
                WHERE status='ACTIVE' AND target_type='FUND' AND EXISTS
                (SELECT 1 FROM ua_factor_value v WHERE v.factor_id=f.id) ORDER BY factor_type,id
                """, (r,n) -> new Factor(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getInt(5)));
    }
    private static String marks(int n) { return String.join(",",Collections.nCopies(n,"?")); }
    /** Find an observation shared by every constituent. The first pricing date must follow it. */
    public Packet analyze(Basket basket, String code, String direction, String date) {
        return calculate(basket,code,direction,date,null);
    }
    private Packet calculate(Basket basket,String code,String direction,String date,Signal recipe) {
        validate(basket);
        check("HIGH".equals(direction) || "LOW".equals(direction), "请选择因子方向");
        var factor = recipe!=null && recipe.definitions!=null ? recipe.factor : factors().stream().filter(f -> f.code.equals(code)).findFirst()
                .orElseThrow(() -> new Invalid("本机缺少有效的因子及观测值，请先同步因子数据"));
        int count = basket.items.size();
        List<Object> args = new ArrayList<>();
        basket.items.forEach(i -> args.add(i.code));
        // Verification must not extend an already submitted backtest with a later quote.
        LocalDate cutoff;
        try { cutoff=recipe==null ? LocalDate.of(9999,12,31) : LocalDate.parse(recipe.end); }
        catch(Exception e){throw new Invalid("无效回测截止日");}
        args.add(cutoff);
        args.add(count);
        List<LocalDate> dates = db.query("""
                SELECT nav_date FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id
                WHERE f.fund_code IN (%s) AND n.nav>0 AND n.nav_date<=? GROUP BY nav_date HAVING COUNT(*)=? ORDER BY nav_date
                """.formatted(marks(count)), (r,n) -> r.getDate(1).toLocalDate(),args.toArray());
        check(!dates.isEmpty(),"成分基金没有共同净值日");
        LocalDate end = dates.get(dates.size()-1);
        var weighted = new WeightedRecipe(db);
        if(recipe!=null && recipe.definitions!=null){
            LocalDate asOf;
            try {asOf=LocalDate.parse(date);}catch(Exception e){throw new Invalid("无效观测日");}
            return plan(basket,factor,direction,asOf,dates,weighted.compute(recipe,basket,asOf,factors()),recipe.definitions);
        }
        args.remove(count);
        args.add(0,code);
        var observations = db.query("""
                SELECT v.value_date FROM ua_factor_value v JOIN ua_factor a ON a.id=v.factor_id
                JOIN ua_fund f ON f.id=v.target_id WHERE a.factor_code=? AND f.fund_code IN (%s)
                GROUP BY v.value_date HAVING COUNT(*)=? ORDER BY v.value_date
                """.formatted(marks(count)), (r,n) -> r.getDate(1).toLocalDate(),args.toArray());
        check(!observations.isEmpty(),"该因子没有覆盖全部成分的共同观测日，请更换因子");
        LocalDate asOf = observations.stream().filter(d -> !d.isAfter(end.minusMonths(3))).max(LocalDate::compareTo).orElse(observations.get(0));
        if (date != null && !date.isBlank()) {
            try { asOf = LocalDate.parse(date); } catch (Exception e) { throw new Invalid("观测日应为 YYYY-MM-DD"); }
            check(observations.contains(asOf),"所选日期缺少共同因子值，请清空日期自动选取");
        }
        Map<String,BigDecimal> raw = new HashMap<>();
        db.query("""
                SELECT f.fund_code,v.factor_value FROM ua_factor_value v JOIN ua_factor a ON a.id=v.factor_id
                JOIN ua_fund f ON f.id=v.target_id WHERE a.factor_code=? AND v.value_date=?
                """, r -> { raw.put(r.getString(1),r.getBigDecimal(2)); },code,asOf);
        return plan(basket,factor,direction,asOf,dates,raw,weighted.capture(factor));
    }
    // Covers every input price in the observation / backtest interval, including missing-day fills.
    // Ordering and decimal normalization make this portable across the three imports.
    private String fingerprint(Basket basket,LocalDate from,LocalDate to) {
        try {
            var hash=MessageDigest.getInstance("SHA-256");
            List<Object> args=new ArrayList<>();
            basket.items.forEach(i -> args.add(i.code));
            args.add(from); args.add(to);
            db.query("""
                SELECT f.fund_code,n.nav_date,n.nav FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id
                WHERE f.fund_code IN (%s) AND n.nav_date BETWEEN ? AND ? ORDER BY f.fund_code,n.nav_date
                """.formatted(marks(basket.items.size())), r->{
                    String row=r.getString(1)+"|"+r.getDate(2)+"|"+r.getBigDecimal(3).stripTrailingZeros().toPlainString()+"\n";
                    hash.update(row.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                },args.toArray());
            return HexFormat.of().formatHex(hash.digest());
        }catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private Packet plan(Basket basket,Factor factor,String direction,LocalDate asOf,List<LocalDate> dates,
                        Map<String,BigDecimal> raw,List<Definition> definitions){
        LocalDate end=dates.get(dates.size()-1);
        LocalDate start = new TreeSet<>(dates).higher(asOf);
        check(start != null && !start.plusDays(30).isAfter(end) && dates.size()-dates.indexOf(start)>=30,"观测日之后须保留至少 30 个共同净值日，请选更早的日期");
        var grades = grade(basket.items,raw,direction.equals("HIGH"));
        var p=seal(basket,new Signal(factor,direction,asOf.toString(),start.toString(),end.toString(),grades,definitions,fingerprint(basket,asOf,end)));
        check(encode(p).getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=65536,"方案超过64 KB，请减少加权成分");
        return p;
    }

    // Average percentile rank for ties. Apply a +/-20% relative tilt, then cap and redistribute.
    static List<Grade> grade(List<Item> items, Map<String,BigDecimal> values, boolean high) {
        int n=items.size(); int[] scores=new int[n], weights=new int[n]; long[] tilted=new long[n];
        long sum=0;
        for (int i=0;i<n;i++) {
            var item=items.get(i); int balance=0;
            for (var other:items) balance += values.get(item.code).compareTo(values.get(other.code));
            scores[i]=(int)Math.round(50.0+ (high?50.0:-50.0)*balance/(n-1));
            tilted[i]=(long)item.ppm*(200+scores[i]);
            sum+=tilted[i];
        }
        int left=WHOLE;
        boolean capped;
        do {
            capped=false;
            for (int i=0;i<n;i++) if (tilted[i]*left>sum*CAP) {
                weights[i]=CAP; left-=CAP; sum-=tilted[i]; tilted[i]=0; capped=true;
            }
        } while (capped);
        int remainder=left; long[] fractions=new long[n];
        for(int i=0;i<n;i++) {
            if (tilted[i]==0) { fractions[i]=-1; continue; }
            weights[i]=(int)(tilted[i]*left/sum);
            fractions[i]=tilted[i]*left%sum; remainder-=weights[i];
        }
        while(remainder-->0) {
            int best=0;
            for(int i=1;i<n;i++) if(fractions[i]>fractions[best]) best=i;
            weights[best]++; fractions[best]=-1;
        }
        List<Grade> result=new ArrayList<>();
        for(int i=0;i<n;i++) {
            check(weights[i]>0 && weights[i]<=CAP,"权重过小，请先调整组合");
            String key=items.get(i).code;
            result.add(new Grade(key,values.get(key).setScale(8,RoundingMode.UNNECESSARY).toPlainString(),scores[i],weights[i]));
        }
        return result;
    }
    public Packet verify(Packet packet,String expected) {
        check(packet != null && packet.body != null, "请选择有效的交接文件");
        Body body=packet.body;
        check(body.basket!=null,"缺少交接组合");
        var src=body.basket.source();
        check(src==null ? VERSION.equals(body.version) && RELEASE.equals(body.release)
                : "UA-HANDOFF-v2".equals(body.version) && src.reference()!=null && src.navBatch()!=null && src.navBatch().equals(body.release),"协议或行情快照版本不一致");
        check(expected.equals(body.stage) && (body.signal==null)==RESEARCH.equals(expected),"文件阶段不匹配，请选择上一步导出的文件");
        check(seal(body.basket,body.signal).digest.equals(packet.digest),"文件摘要不匹配，请重新导出");
        validate(body.basket);
        if (body.signal!=null) {
            Signal s=body.signal;
            check(s.factor!=null,"缺少因子定义");
            var calculated=calculate(body.basket,s.factor.code,s.direction,s.asOf,s);
            var c=calculated.body.signal;
            check(s.navFingerprint==null || s.navFingerprint.equals(c.navFingerprint),
                  "原回测区间净值已修订，请重新预览配权并提交新方案，原记录保留");
            if(s.navFingerprint==null){
                // Old local packets have no stored prices. Require a new preview after a later
                // revision inside their observation window, even when the ranking is unchanged.
                var params=new ArrayList<Object>();
                body.basket.items.forEach(i->params.add(i.code));
                params.add(s.asOf);params.add(s.end);params.add(packet.digest);
                check(!Boolean.TRUE.equals(db.queryForObject("""
                  SELECT EXISTS(SELECT 1 FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id
                    WHERE f.fund_code IN (%s) AND n.nav_date BETWEEN ? AND ?
                    AND n.updated_at>(SELECT received_at FROM ua_handoff WHERE digest=?))
                  """.formatted(marks(body.basket.items.size())),Boolean.class,params.toArray())),
                    "历史方案未保存价格校验值，且净值已更新，请重新预览并提交新方案");
            }
            // Legacy v3 custom packets carry no recipe: only accept if the identical version exists locally.
            if(s.navFingerprint==null || s.definitions==null && c.definitions!=null){
                calculated=seal(body.basket,new Signal(c.factor,c.direction,c.asOf,c.start,c.end,c.grades,
                        s.definitions==null?null:c.definitions,s.navFingerprint==null?null:c.navFingerprint));
            }
            check(packet.equals(calculated),
                    "复算结果已变化，请核对因子版本、净值和权重，重新预览并提交新方案");
        }
        return packet;
    }
    public Packet receive(Upload upload, String stage, long actor) {
        return receive(decode(upload.file),stage,actor,"FILE");
    }
    Packet receiveLan(Packet p,String stage,long actor){return receive(p,stage,actor,"LAN");}
    private Packet receive(Packet p,String stage,long actor,String origin){
        verify(p,stage);
        if(p.body.basket.source()!=null) {
            var parent=seal(p.body.basket,null);
            check(Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM wm_publication WHERE digest=?)",Boolean.class,parent.digest)),
                  "请先在联合版正式发布此组合");
        }
        if (p.body.signal!=null) save(seal(p.body.basket,null),actor,origin);
        return save(p,actor,origin);
    }
    public Packet submit(Packet p, long actor) { return save(verify(p,SIGNAL),actor,"LOCAL"); }
    private Packet save(Packet p,long actor,String origin) {
        String parent=p.body.signal==null ? null : seal(p.body.basket,null).digest;
        db.update("""
                INSERT INTO ua_handoff(digest,stage,parent_digest,packet,received_by,origin) VALUES(?,?,?,?,?,?)
                ON DUPLICATE KEY UPDATE digest=digest
                """,p.digest,p.body.stage,parent,encode(p),actor,origin);
        return p;
    }
    public Packet read(String id,String stage,boolean lock) {
        var rows=db.queryForList("SELECT packet FROM ua_handoff WHERE digest=? AND stage=?"+(lock?" FOR UPDATE":""),String.class,id,stage);
        check(rows.size()==1,"未找到该阶段的交接记录，请先导入或刷新");
        return decode(rows.get(0));
    }
    public List<Entry> inbox(String stage) { return inbox(stage,null); }
    public List<Entry> inbox(String stage,Long owner) {
        return db.query("""
                SELECT h.packet,DATE_FORMAT(h.received_at,'%Y-%m-%d %H:%i:%s'),u.display_name,h.origin,
                       h.strategy_id,h.backtest_id,h.product_id,p.status,p.product_name,r.cumulative_return,r.max_drawdown
                FROM ua_handoff h JOIN ua_user u ON u.id=h.received_by
                LEFT JOIN portfolio_product p ON p.id=h.product_id
                LEFT JOIN strategy_backtest_result r ON r.backtest_id=h.backtest_id
                WHERE h.stage=? AND (? IS NULL OR EXISTS (
                       SELECT 1 FROM wm_publication w WHERE w.digest=COALESCE(h.parent_digest,h.digest) AND w.publisher=?
                   ) OR (h.received_by=? AND JSON_EXTRACT(h.packet,'$.body.basket.source') IS NULL))
                   ORDER BY h.received_at DESC,h.digest
                """, (r,n) -> new Entry(decode(r.getString(1)),r.getString(2),r.getString(3),r.getString(4),
                r.getObject(5,Long.class),r.getObject(6,Long.class),r.getObject(7,Long.class),r.getString(8),r.getString(9),
                r.getBigDecimal(10),r.getBigDecimal(11)), stage,owner,owner,owner);
    }
}
