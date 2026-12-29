package com.example.advisor.auth.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "advisor.unified", havingValue = "true")
@RequiredArgsConstructor
public class PersonalAccountService {
    private final SimpleTokenStore sessions;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private static final Pattern PASSWORD = Pattern.compile("(?=.*[a-zA-Z])(?=.*[0-9])[^\\p{Z}\\p{C}]{8,32}");
    private static final Map<String,String> DEFAULTS = Map.of(
        "target", "资产配置", "maxDD", "", "interest", "", "focus", "",
        "tickers", "显示", "scope", "自选相关", "range", "252", "density", "标准");
    private static final Map<String,Set<String>> OPTIONS = Map.of(
        "risk", Set.of("稳健型", "平衡型", "进取型"),
        "target", Set.of("稳健收益", "长期成长", "主题投资", "资产配置"),
        "tickers", Set.of("显示", "隐藏"), "scope", Set.of("自选相关", "最新讨论"),
        "range", Set.of("63", "126", "252"), "density", Set.of("标准", "紧凑"));

    private record Account(long id, String username, String name, String bio, String risk,
                           ObjectNode preferences, List<String> roles) {
        Map<String,Object> response() {
            Map<String,Object> values = new LinkedHashMap<>();
            values.put("userId", id);
            values.put("username", username);
            values.put("displayName", name);
            values.put("roles", roles);
            values.put("bio", bio);
            values.put("risk", risk);
            DEFAULTS.forEach((key, value) -> values.put(key, preferences.path(key).asText(value)));
            return values;
        }
    }

    private ObjectNode preferences(String value) {
        if (value == null) return json.createObjectNode();
        try {
            if (json.readTree(value) instanceof ObjectNode obj) return obj;
        } catch (JsonProcessingException ignored) {
            // The database column is JSON. A non-object cannot be safely merged.
        }
        throw new BusinessException(500, "研究偏好格式异常，请联系管理员");
    }

    private Account current(String token, boolean lock) {
        Long id = sessions.resolve(token);
        if (id == null) throw new BusinessException(401, "请重新登录");
        List<String> roles = db.queryForList("""
            SELECT r.role_code FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id
            WHERE ur.user_id=? AND r.status=1 ORDER BY r.id
            """, String.class, id);
        String sql = """
            SELECT username,COALESCE(NULLIF(display_name,''),username),COALESCE(signature,''),
                   COALESCE(NULLIF(risk_preference,''),'平衡型'),research_preferences
            FROM ua_user WHERE id=? AND status=1
            """;
        var rows = db.query(sql + (lock ? " FOR UPDATE" : ""),
            (rs, i) -> new Account(id, rs.getString(1), rs.getString(2), rs.getString(3),
                                   rs.getString(4), preferences(rs.getString(5)), roles), id);
        if (rows.isEmpty() || roles.isEmpty() || !id.equals(sessions.resolve(token))) {
            sessions.revoke(token);
            throw new BusinessException(401, "账户状态已变更，请重新登录");
        }
        return rows.get(0);
    }

    public Map<String,Object> profile(String token) {
        return current(token, false).response();
    }

    @Transactional
    public Map<String,Object> update(String token, JsonNode changes) {
        // Lock the source row so two tabs editing different sections retain each other's changes.
        Account account = current(token, true);
        if (!changes.isObject() || changes.isEmpty()) throw new BusinessException(400, "请填写要修改的资料");
        String name = account.name(), bio = account.bio(), risk = account.risk();
        var fields = changes.fields();
        while (fields.hasNext()) {
            var item = fields.next();
            String key = item.getKey();
            if (!item.getValue().isTextual()) throw new BusinessException(400, "个人资料格式不正确");
            String value = item.getValue().textValue().strip();
            if (value.codePoints().anyMatch(c -> (Character.isISOControl(c) && !(key.equals("bio") && c == '\n'))
                    || Character.getType(c) == Character.FORMAT)) {
                throw new BusinessException(400, "请移除不可见字符");
            }
            if (key.equals("displayName")) {
                if (value.isBlank() || value.length() > 32) throw new BusinessException(400, "显示名称应为 1 至 32 个字符");
                name = value;
            } else if (key.equals("bio")) {
                if (value.length() > 100) throw new BusinessException(400, "个人简介最多 100 个字符");
                bio = value;
            } else {
                if (!key.equals("risk") && !DEFAULTS.containsKey(key)) throw new BusinessException(400, "包含不可编辑的资料");
                if (!account.roles().contains("RESEARCHER")) throw new BusinessException(403, "仅研究员可修改研究偏好");
                if (OPTIONS.containsKey(key) && !OPTIONS.get(key).contains(value)) throw new BusinessException(400, "请选择有效的研究设置");
                if (key.equals("maxDD") && !value.isEmpty() &&
                    (!value.matches("\\d{1,3}(\\.\\d)?") || Double.parseDouble(value) > 100)) {
                    throw new BusinessException(400, "最大回撤应在 0 至 100 之间，最多一位小数");
                }
                if (key.equals("interest") && value.length() > 32 || key.equals("focus") && value.length() > 80)
                    throw new BusinessException(400, "偏好类型或关注标签过长");
                if (key.equals("risk")) risk = value;
                else account.preferences().put(key, value);
            }
        }
        db.update("""
            UPDATE ua_user SET display_name=?, signature=?, risk_preference=COALESCE(?,risk_preference),
                research_preferences=COALESCE(?,research_preferences)
            WHERE id=? AND status=1
            """, name, bio, changes.has("risk") ? risk : null,
                DEFAULTS.keySet().stream().anyMatch(changes::has) ? account.preferences().toString() : null, account.id());
        return new Account(account.id(), account.username(), name, bio, risk, account.preferences(), account.roles()).response();
    }

    @Transactional
    public void changePassword(String token, JsonNode input) {
        Account account = current(token, true);
        if (!input.isObject() || input.size() != 2 || !input.path("oldPassword").isTextual()
                || !input.path("newPassword").isTextual()) throw new BusinessException(400, "请填写原密码和新密码");
        String old = input.get("oldPassword").textValue(), next = input.get("newPassword").textValue();
        if (next.length() > 64 || !PASSWORD.matcher(next).matches() || next.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new BusinessException(400, "新密码需为 8 至 32 位，包含字母和数字，不含空白，最多 72 字节");
        String stored = db.queryForObject("SELECT password_hash FROM ua_user WHERE id=?", String.class, account.id());
        if (old.isEmpty() || old.getBytes(StandardCharsets.UTF_8).length > 72 || !encoder.matches(old, stored))
            throw new BusinessException(400, "原密码不正确");
        if (next.equals(old)) throw new BusinessException(400, "新密码不能与原密码相同");
        db.update("UPDATE ua_user SET password_hash=? WHERE id=?", encoder.encode(next), account.id());
        sessions.revokeAll(account.id());
    }
}
