package com.example.advisor.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.customer.entity.Customer;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CustomerMapper extends BaseMapper<Customer> {
    @org.apache.ibatis.annotations.Select("SELECT CASE WHEN status='VALID' AND expire_time>NOW() THEN 'VALID' ELSE 'EXPIRED' END FROM customer_risk_assessment WHERE customer_id=#{id} ORDER BY assess_time DESC,id DESC LIMIT 1")
    String assessmentState(Long id);
    @org.apache.ibatis.annotations.Select("SELECT id FROM customer WHERE id=#{id} FOR UPDATE")
    Long lockOpening(Long id);
    @org.apache.ibatis.annotations.Select("""
      SELECT (SELECT status='VERIFIED' AND verified_at IS NOT NULL FROM client_identity_verification
        WHERE customer_id=#{customer} AND product_id=#{product} AND verification_scene='PURCHASE'
        ORDER BY verified_at DESC,id DESC LIMIT 1)
      AND NOT EXISTS (SELECT 1 FROM agreement_template t WHERE t.status='ACTIVE'
         AND t.template_code NOT LIKE '%DEMO%' AND t.template_code NOT LIKE '%E2E%' AND t.template_code NOT LIKE '%TEST%'
         AND NOT EXISTS (SELECT 1 FROM investment_agreement a WHERE a.template_id=t.id AND a.signed_version=t.version
           AND a.customer_id=#{customer} AND a.product_id=#{product} AND a.status='SIGNED'))
    """)
    Boolean canOpen(Long customer,Long product);
    @org.apache.ibatis.annotations.Select("SELECT opening_cash FROM wm_course_settings WHERE id=1")
    java.math.BigDecimal openingCash();
    @org.apache.ibatis.annotations.Delete("DELETE FROM wm_kyc_draft WHERE customer_id=#{id}")
    void clearKycDraft(Long id);

}
