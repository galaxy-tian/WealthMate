package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/simulations")
@ConditionalOnProperty(name = "advisor.unified", havingValue = "true")
public class SimulationController {
    private final AuthService auth;
    private final JdbcTemplate db;

    public SimulationController(AuthService auth, JdbcTemplate db) {
        this.auth = auth;
        this.db = db;
    }

    private long owner(String header) {
        var user = auth.getUserInfo(header, null);
        if (!user.getRoles().contains("RESEARCHER")) throw new BusinessException(403, "仅研究员可操作模拟组合");
        return user.getUserId();
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(400, message);
    }

    private static void checkKey(String key) {
        check(key.matches("[A-Za-z0-9_-]{1,64}"), "组合标识限 1 至 64 位字母、数字、横杠及下划线");
    }

    private static BusinessException conflict() {
        return new BusinessException(409, "组合已在其他窗口更新或删除，请刷新后重试");
    }

    private static final String OWNED = """
            FROM ua_simulation s JOIN ua_portfolio p ON p.id = s.portfolio_id AND p.owner_id = s.owner_id
            """;

    private List<ObjectNode> read(long user, Long portfolio) {
        Map<Long, ObjectNode> results = new LinkedHashMap<>();
        String sql = """
                SELECT p.id, p.name, s.client_key, s.revision, s.equal_weight,
                       UNIX_TIMESTAMP(p.updated_at) * 1000 AS modified_ms, i.fund_id, i.weight
                """ + OWNED + """
                LEFT JOIN ua_portfolio_item i ON i.portfolio_id = p.id
                WHERE s.owner_id = ? AND p.portfolio_type = 'SIMULATION'
                """ + (portfolio == null ? "" : " AND p.id = ? ") + """
                ORDER BY p.updated_at DESC, p.id DESC, i.sort_no, i.id
                """;
        db.query(sql, rs -> {
            long id = rs.getLong("id");
            ObjectNode item = results.get(id);
            if (item == null) {
                item = JsonNodeFactory.instance.objectNode();
                item.put("key", rs.getString("client_key"));
                item.put("portfolioId",id);
                item.put("revision", rs.getLong("revision"));
                item.put("name", rs.getString("name"));
                item.put("time", rs.getLong("modified_ms"));
                item.putArray("ids");
                if (rs.getBoolean("equal_weight")) item.putNull("weights");
                else item.putArray("weights");
                results.put(id, item);
            }
            if (rs.getObject("fund_id") != null) {
                item.withArray("ids").add(rs.getLong("fund_id"));
                if (item.get("weights").isArray()) item.withArray("weights").add(rs.getBigDecimal("weight"));
            }
        }, portfolio == null ? new Object[]{user} : new Object[]{user, portfolio});
        return new ArrayList<>(results.values());
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<List<ObjectNode>> list(@RequestHeader("Authorization") String header) {
        return ApiResponse.ok(read(owner(header), null));
    }

    private long lock(long user, String key, long revision) {
        var ids = db.queryForList("SELECT p.id " + OWNED + """
                WHERE s.owner_id = ? AND p.portfolio_type = 'SIMULATION'
                  AND BINARY s.client_key = ? AND s.revision = ? FOR UPDATE
                """, Long.class, user, key, revision);
        if (ids.isEmpty()) throw conflict();
        return ids.get(0);
    }

    @PutMapping("/{key}")
    @Transactional
    public ApiResponse<ObjectNode> save(@RequestHeader("Authorization") String header,
                                        @PathVariable("key") String key, @RequestBody JsonNode body) {
        long user = owner(header);
        checkKey(key);
        JsonNode version = body.path("revision");
        check(version.isIntegralNumber() && version.canConvertToLong() && version.longValue() >= 0, "组合版本无效");
        long revision = version.longValue();
        String name = body.path("name").asText("").strip();
        check(body.path("name").isTextual() && !name.isBlank() && name.length() <= 160
                && name.chars().noneMatch(Character::isISOControl), "请输入 1 至 160 个字符的组合名称");
        JsonNode entries = body.path("ids");
        int count = entries.size();
        check(entries.isArray() && count >= 2 && count <= 68, "组合需包含 2 至 68 只基金");
        List<Long> ids = new ArrayList<>(count);
        for (JsonNode id : entries) {
            check(id.isIntegralNumber() && id.canConvertToLong() && id.longValue() > 0
                    && !ids.contains(id.longValue()), "基金编号无效或重复");
            ids.add(id.longValue());
        }

        JsonNode supplied = body.path("weights");
        boolean equal = supplied.isNull();
        check(equal || supplied.isArray() && supplied.size() == count, "权重数量与基金数量不一致");
        List<BigDecimal> weights = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            if (equal) {
                // A strategy handoff uses millionths, so split the rounding remainder deterministically.
                int units = 1_000_000 / count + (i < 1_000_000 % count ? 1 : 0);
                weights.add(BigDecimal.valueOf(units, 4));
            } else {
                JsonNode number = supplied.get(i);
                check(number.isNumber() && Double.isFinite(number.doubleValue()), "权重必须为数字");
                BigDecimal weight = number.decimalValue().stripTrailingZeros();
                check(weight.signum() > 0 && weight.scale() <= 4 && weight.compareTo(BigDecimal.valueOf(100)) <= 0,
                        "权重必须为正数，最多保留 4 位小数");
                weights.add(weight);
            }
        }
        check(weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(BigDecimal.valueOf(100)) == 0,
                "权重合计应为 100%");
        String marks = String.join(",", Collections.nCopies(count, "?"));
        var active = db.queryForList("SELECT id FROM ua_fund WHERE status=1 AND id IN (" + marks + ") FOR SHARE",
                Long.class, ids.toArray());
        check(active.size() == count, "组合包含不可用的基金，请刷新后重试");

        long id;
        if (revision == 0) {
            db.update("""
                    INSERT INTO ua_portfolio(owner_id, name, portfolio_type, source_dimension)
                    VALUES(?, ?, 'SIMULATION', 'WEALTHMATE')
                    """, user, name);
            id = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
            try {
                db.update("INSERT INTO ua_simulation(portfolio_id, owner_id, client_key, equal_weight) VALUES(?,?,?,?)",
                        id, user, key, equal);
            } catch (DuplicateKeyException duplicate) {
                throw conflict();
            }
        } else {
            id = lock(user, key, revision);
            db.update("UPDATE ua_portfolio SET name=?, updated_at=CURRENT_TIMESTAMP WHERE id=? AND owner_id=?",
                    name, id, user);
            db.update("UPDATE ua_simulation SET revision=revision+1, equal_weight=? WHERE portfolio_id=?", equal, id);
            db.update("DELETE FROM ua_portfolio_item WHERE portfolio_id=?", id);
        }
        List<Object[]> items = new ArrayList<>(count);
        for (int i = 0; i < count; i++) items.add(new Object[]{id, ids.get(i), weights.get(i), i + 1});
        db.batchUpdate("""
                INSERT INTO ua_portfolio_item(portfolio_id, fund_id, weight, sort_no, add_source)
                VALUES(?, ?, ?, ?, 'WEALTHMATE')
                """, items);
        return ApiResponse.ok(read(user, id).get(0));
    }

    @PostMapping("/publish")
    @Transactional
    public ApiResponse<?> publish(@RequestHeader("Authorization") String header, @RequestBody JsonNode body) {
        long user=owner(header);
        String key=body.path("key").asText(""), request=body.path("requestId").asText("");
        checkKey(key); checkKey(request);
        long revision=body.path("revision").asLong(-1);
        long id=lock(user,key,revision);
        var book=new com.unified.flow.FlowBook(db);
        var previous=db.queryForList("SELECT digest,portfolio_id,revision FROM wm_publication WHERE publisher=? AND (request_id=? OR (portfolio_id=? AND revision=?)) FOR UPDATE",user,request,id,revision);
        if(!previous.isEmpty()){
            if(previous.size()!=1 || ((Number)previous.get(0).get("portfolio_id")).longValue()!=id ||
               ((Number)previous.get(0).get("revision")).longValue()!=revision)
                throw new BusinessException(409,"请求号已用于另一版本");
            return ApiResponse.ok(book.read((String)previous.get(0).get("digest"),"RESEARCH",false));
        }
        String batch=db.queryForObject("""
          SELECT CONCAT('NAV-',DATE_FORMAT(MAX(n.nav_date),'%Y%m%d'),'-',COUNT(*),'-',COALESCE(MAX(UNIX_TIMESTAMP(n.updated_at)),0))
          FROM ua_nav n JOIN ua_portfolio_item i ON i.fund_id=n.fund_id WHERE i.portfolio_id=?
          """, String.class,id);
        if(batch==null)throw new BusinessException(409,"未取得成分净值");
        try {
            var packet=book.publish(id,user,new com.unified.flow.FlowBook.Source(id,revision,user,java.util.UUID.randomUUID().toString(),batch));
            db.update("INSERT INTO wm_publication(portfolio_id,revision,publisher,request_id,digest) VALUES(?,?,?,?,?)",id,revision,user,request,packet.digest());
            return ApiResponse.ok(packet);
        } catch(com.unified.flow.FlowBook.Invalid e) { throw new BusinessException(400,e.getMessage()); }
    }

    @PostMapping("/from-pool/{id}")
    @Transactional
    public ApiResponse<ObjectNode> convert(@RequestHeader("Authorization") String header,@PathVariable("id") long id) {
        long user=owner(header);
        var rows=db.queryForList("SELECT name FROM ua_portfolio WHERE id=? AND owner_id=? AND portfolio_type='RESEARCH_POOL' FOR UPDATE",String.class,id,user);
        check(rows.size()==1,"请使用本人的研究池");
        var ids=db.queryForList("SELECT fund_id FROM ua_portfolio_item WHERE portfolio_id=? ORDER BY sort_no,id FOR UPDATE",Long.class,id);
        var body=JsonNodeFactory.instance.objectNode().put("name",rows.get(0)).put("revision",0).putNull("weights");
        var array=body.putArray("ids");ids.forEach(i->array.add(i.longValue()));
        var result=save(header,"pool_"+java.util.UUID.randomUUID(),body);
        db.update("INSERT INTO wm_pool_source(portfolio_id,pool_id,source_funds) VALUES(?,?,?)",result.getData().path("portfolioId").asLong(),id,array.toString());
        return result;
    }

    @DeleteMapping("/{key}")
    @Transactional
    public ApiResponse<Void> delete(@RequestHeader("Authorization") String header,
                                    @PathVariable("key") String key,
                                    @RequestParam(name="revision", defaultValue="") String revision) {
        long user = owner(header);
        checkKey(key);
        check(revision.matches("[1-9][0-9]{0,17}"), "删除时请提供当前组合版本");
        long id = lock(user, key, Long.parseLong(revision));
        db.update("DELETE FROM ua_portfolio WHERE id=? AND owner_id=? AND portfolio_type='SIMULATION'", id, user);
        return ApiResponse.ok(null);
    }
}
