package com.example.advisor.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface CustomerRiskAssessmentMapper extends BaseMapper<CustomerRiskAssessment> {

    @Select("""
            SELECT
                a.id,
                a.customer_id,
                a.batch_no,
                a.total_score,
                a.risk_level,
                a.assess_time,
                a.expire_time,
                a.status,
                a.created_at,
                a.updated_at,
                qctx.questionnaire_code,
                qctx.questionnaire_version
            FROM customer_risk_assessment a
            JOIN (
                SELECT
                    ans.customer_id,
                    ans.batch_no,
                    MIN(q.questionnaire_code) AS questionnaire_code,
                    MAX(q.questionnaire_version) AS questionnaire_version,
                    COUNT(*) AS formal_answer_count
                FROM customer_kyc_answer ans
                JOIN customer_kyc_question q ON q.id = ans.question_id
                WHERE q.status = 'ACTIVE'
                  AND q.test_data = 0
                  AND q.questionnaire_code LIKE 'RISK_ASSESSMENT_%'
                  AND q.effective_from IS NOT NULL
                  AND q.effective_from <= #{now}
                  AND (q.effective_to IS NULL OR q.effective_to > #{now})
                GROUP BY ans.customer_id, ans.batch_no
                HAVING formal_answer_count > 0
                   AND COUNT(DISTINCT q.questionnaire_code) = 1
            ) qctx ON qctx.customer_id = a.customer_id AND qctx.batch_no = a.batch_no
            WHERE a.customer_id = #{customerId}
              AND a.status = 'VALID'
              AND a.expire_time IS NOT NULL
              AND a.expire_time > #{now}
              AND NOT EXISTS (
                  SELECT 1
                  FROM customer_kyc_answer bad_ans
                  JOIN customer_kyc_question bad_q ON bad_q.id = bad_ans.question_id
                  WHERE bad_ans.customer_id = a.customer_id
                    AND bad_ans.batch_no = a.batch_no
                    AND (
                        bad_q.status <> 'ACTIVE'
                        OR bad_q.test_data <> 0
                        OR bad_q.questionnaire_code NOT LIKE 'RISK_ASSESSMENT_%'
                        OR bad_q.effective_from IS NULL
                        OR bad_q.effective_from > #{now}
                        OR (bad_q.effective_to IS NOT NULL AND bad_q.effective_to <= #{now})
                    )
              )
            ORDER BY a.assess_time DESC, a.created_at DESC, a.id DESC
            LIMIT 1
            """)
    @Results(id = "CustomerRiskAssessmentContextMap", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "customer_id", property = "customerId"),
            @Result(column = "batch_no", property = "batchNo"),
            @Result(column = "total_score", property = "totalScore"),
            @Result(column = "risk_level", property = "riskLevel"),
            @Result(column = "assess_time", property = "assessTime"),
            @Result(column = "expire_time", property = "expireTime"),
            @Result(column = "status", property = "status"),
            @Result(column = "created_at", property = "createdAt"),
            @Result(column = "updated_at", property = "updatedAt"),
            @Result(column = "questionnaire_code", property = "questionnaireCode"),
            @Result(column = "questionnaire_version", property = "questionnaireVersion")
    })
    CustomerRiskAssessment selectLatestFormalValid(@Param("customerId") Long customerId,
                                                   @Param("now") LocalDateTime now);
}
