package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiRiskContextServiceImplTest {

    private CustomerRiskAssessmentMapper assessmentMapper;
    private AiRiskContextServiceImpl service;

    @BeforeEach
    void setUp() {
        assessmentMapper = mock(CustomerRiskAssessmentMapper.class);
        service = new AiRiskContextServiceImpl(assessmentMapper);
    }

    @Test
    void latestFormalValidMapsHighRiskAssessmentWithTrustedFacts() {
        CustomerRiskAssessment assessment = new CustomerRiskAssessment();
        assessment.setId(202L);
        assessment.setCustomerId(1L);
        assessment.setBatchNo("KYC178178372915476b75dcc");
        assessment.setQuestionnaireCode("RISK_ASSESSMENT_FORMAL_2026");
        assessment.setQuestionnaireVersion(1);
        assessment.setRiskLevel("HIGH");
        assessment.setTotalScore(new BigDecimal("92.000000"));
        assessment.setAssessTime(LocalDateTime.of(2026, 6, 18, 19, 55, 29));
        assessment.setExpireTime(LocalDateTime.of(2027, 6, 18, 19, 55, 29));
        assessment.setStatus("VALID");
        assessment.setUpdatedAt(LocalDateTime.of(2026, 6, 18, 19, 55, 29));
        when(assessmentMapper.selectLatestFormalValid(eq(1L), notNull())).thenReturn(assessment);

        Optional<AiRiskContext> optional = service.latestFormalValid(1L);

        assertThat(optional).isPresent();
        AiRiskContext context = optional.orElseThrow();
        assertThat(context.getAssessmentId()).isEqualTo(202L);
        assertThat(context.getQuestionnaireId()).isEqualTo("RISK_ASSESSMENT_FORMAL_2026");
        assertThat(context.getRiskLevel()).isEqualTo("HIGH");
        assertThat(context.getRiskLevelLabel()).isEqualTo("高风险");
        assertThat(context.getTotalScore()).isEqualByComparingTo("92.000000");

        AiContextSummary summary = service.toSummary(context);
        assertThat(summary.getHasValidRiskAssessment()).isTrue();
        assertThat(summary.getRiskLevelLabel()).isEqualTo("高风险");
        assertThat(summary.getRiskScore()).isEqualByComparingTo("92.000000");

        String trustedFacts = service.trustedFacts(context);
        assertThat(trustedFacts).contains("当前风险等级：高风险");
        assertThat(trustedFacts).contains("当前风险得分：92/100");
    }
}
