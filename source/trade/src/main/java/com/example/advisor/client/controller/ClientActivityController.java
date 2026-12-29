package com.example.advisor.client.controller;

import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.ApiResponse;
import java.util.HashSet;
import java.util.List;
import com.example.advisor.common.exception.BusinessException;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** Cross-account statistics: compute over a customer's entire book, not the current UI page. */
@RestController
@RequestMapping("/api/client/activity")
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
@RequiredArgsConstructor
public class ClientActivityController {
    private final ClientIdentityResolver identity;
    private final JdbcTemplate db;

    public record Card(String bankName, String cardNo, String description) {}
    public record Edit(Long revision, String objective, String horizon, String interests, List<Card> cards) {}

    private String check(String raw, int limit) {
        String text = raw == null ? "" : raw.strip();
        if (text.length() > limit || text.replaceAll("[ -]", "").matches(".*[0-9]{10,}.*")) {
            throw new BusinessException(400, "内容过长或包含完整号码，请勿填写真实账户信息");
        }
        return text;
    }

    @Transactional
    @PutMapping("/profile")
    public ApiResponse<Map<String,Object>> edit(@RequestHeader("Authorization") String auth, @RequestBody Edit edit) {
        long customer = identity.requireClient(auth).getCustomerId();
        if (edit.revision() == null || edit.cards() == null || edit.cards().size() > 10) {
            throw new BusinessException(400, "请提交完整资料，模拟银行卡最多 10 张");
        }
        db.update("INSERT IGNORE INTO wm_activity_revision(customer_id) VALUES(?)", customer);
        if (db.update("UPDATE wm_activity_revision SET revision=revision+1 WHERE customer_id=? AND revision=?",
                customer, edit.revision()) != 1) {
            throw new BusinessException(409, "资料已更新，请刷新后重试");
        }
        db.update("""
            INSERT INTO ua_customer_preference(customer_id,objective,horizon,interests) VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE objective=VALUES(objective),horizon=VALUES(horizon),interests=VALUES(interests)
            """,customer,check(edit.objective(),100),check(edit.horizon(),50),check(edit.interests(),150));
        db.update("DELETE FROM ua_bank_link WHERE customer_id=?",customer);
        var keys = new HashSet<String>();
        int sort = 0;
        for (Card item:edit.cards()) {
            if (item == null || item.cardNo() == null || !item.cardNo().matches("[0-9]{4}")) {
                throw new BusinessException(400, "模拟银行卡仅需填写四位数字尾号");
            }
            String bank = check(item.bankName(),64);
            if (bank.isEmpty() || !keys.add(bank+":"+item.cardNo())) {
                throw new BusinessException(400, "请填写开户行，同一银行与尾号不能重复");
            }
            db.update("INSERT INTO ua_bank_link(customer_id,bank_name,last_four,purpose,sort_no) VALUES(?,?,?,?,?)",
                    customer,bank,item.cardNo(),check(item.description(),120),++sort);
        }
        return profile(auth);
    }

    @Transactional(readOnly=true)
    @GetMapping("/profile")
    public ApiResponse<Map<String,Object>> profile(@RequestHeader("Authorization") String auth) {
        long customer = identity.requireClient(auth).getCustomerId();
        var data = db.queryForMap("""
            SELECT c.email,c.age,c.region,DATE(c.created_at) AS joined,p.objective,p.horizon,p.interests,
              COALESCE((SELECT revision FROM wm_activity_revision WHERE customer_id=c.id),0) AS revision,
              (SELECT COUNT(*) FROM user_favorite WHERE user_id=u.id) +
              (SELECT COUNT(*) FROM ua_product_favorite WHERE user_id=u.id) AS follows
            FROM customer c JOIN ua_user u ON u.customer_id=c.id
            LEFT JOIN ua_customer_preference p ON c.id=p.customer_id WHERE c.id=?
            """,customer);
        data.put("cards",db.queryForList("""
            SELECT bank_name AS bankName,last_four AS cardNo,purpose AS description
            FROM ua_bank_link WHERE customer_id=? ORDER BY sort_no
            """,customer));
        return ApiResponse.ok(data);
    }

    @GetMapping("/income")
    public ApiResponse<Map<String,Object>> income(@RequestHeader("Authorization") String auth,
              @RequestParam(required=false) Long productId, @RequestParam(required=false) Long fundId,
              @RequestParam(required=false) String incomeType) {
        long customer = identity.requireClient(auth).getCustomerId();
        var days = db.queryForList("""
            SELECT i.income_date AS incomeDate,SUM(i.income_amount) AS incomeAmount,
                   SUM(SUM(i.income_amount)) OVER (ORDER BY i.income_date) AS accumulatedIncome
            FROM income_detail i JOIN wealth_account w ON w.id=i.account_id
            WHERE w.customer_id=? AND w.is_test_data=0 AND w.status IN ('ACTIVE','OPEN') AND
              (? IS NULL OR i.product_id=?) AND (? IS NULL OR i.fund_id=?) AND (? IS NULL OR i.income_type=?)
            GROUP BY i.income_date ORDER BY i.income_date DESC
            """,customer,productId,productId,fundId,fundId,incomeType,incomeType);
        var types = db.queryForList("""
            SELECT i.income_type AS incomeType,SUM(ABS(i.income_amount)) AS amount
            FROM income_detail i JOIN wealth_account w ON w.id=i.account_id
            WHERE w.customer_id=? AND w.is_test_data=0 AND w.status IN ('ACTIVE','OPEN') AND
              (? IS NULL OR i.product_id=?) AND (? IS NULL OR i.fund_id=?) AND (? IS NULL OR i.income_type=?)
            GROUP BY i.income_type
            """,customer,productId,productId,fundId,fundId,incomeType,incomeType);
        return ApiResponse.ok(Map.of("days",days,"types",types));
    }

    @GetMapping("/flows")
    public ApiResponse<List<Map<String,Object>>> flows(@RequestHeader("Authorization") String auth,
              @RequestParam(required=false) Long productId) {
        long customer = identity.requireClient(auth).getCustomerId();
        return ApiResponse.ok(db.queryForList("""
            SELECT t.flow_type AS flowType,SUM(t.amount) AS amount
            FROM transaction_flow t JOIN wealth_account w ON w.id=t.account_id AND w.customer_id=t.customer_id
            WHERE w.customer_id=? AND w.is_test_data=0 AND w.status IN ('ACTIVE','OPEN')
              AND t.status='SUCCESS' AND (? IS NULL OR t.product_id=?) GROUP BY t.flow_type
            """,customer,productId,productId));
    }
}
