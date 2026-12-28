package com.example.advisor.client.controller;

import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/client/workspace")
@RequiredArgsConstructor
public class ClientWorkspaceController {
    private final ClientIdentityResolver identity;
    private final JdbcTemplate db;
    private final ObjectMapper json;

    @GetMapping("/agreements")
    public ApiResponse<?> agreements(@RequestHeader("Authorization") String header) {
        long id=identity.requireClient(header).getCustomerId();
        return ApiResponse.ok(db.queryForList("""
            SELECT a.id,a.agreement_no AS agreementNo,a.product_id AS productId,a.customer_id AS customerId,
              a.template_id AS templateId,a.signed_at AS signedAt,a.status,a.signed_version AS version,
              COALESCE(a.signed_title,t.template_name,'历史协议') AS templateName,a.signed_content AS content
            FROM investment_agreement a LEFT JOIN agreement_template t ON t.id=a.template_id
            WHERE a.customer_id=? AND a.status='SIGNED' ORDER BY a.signed_at DESC,a.id DESC
            """,id));
    }

    @GetMapping("/draft")
    public ApiResponse<?> draft(@RequestHeader("Authorization") String header) throws Exception {
        var list=db.queryForList("SELECT answers FROM wm_kyc_draft WHERE customer_id=?",String.class,identity.requireClient(header).getCustomerId());
        return ApiResponse.ok(list.isEmpty()?Map.of():json.readTree(list.get(0)));
    }

    @PutMapping("/draft") @Transactional(rollbackFor=Exception.class)
    public ApiResponse<?> save(@RequestHeader("Authorization") String header,@RequestBody Map<Long,Long> answers) throws Exception {
        long id=identity.requireClient(header).getCustomerId();
        for(var e:answers.entrySet()) {
            if(!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM customer_kyc_option WHERE id=? AND question_id=? AND status='ACTIVE')",Boolean.class,e.getValue(),e.getKey())))
                throw new BusinessException(409,"题目版本已变化，请刷新问卷");
        }
        db.update("INSERT INTO wm_kyc_draft(customer_id,answers) VALUES(?,?) ON DUPLICATE KEY UPDATE answers=VALUES(answers)",id,json.writeValueAsString(answers));
        return ApiResponse.ok(null);
    }
}