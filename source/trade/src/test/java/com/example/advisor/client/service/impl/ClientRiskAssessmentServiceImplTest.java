package com.example.advisor.client.service.impl;

import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.client.dto.ClientRiskAssessmentResponse;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientRiskAssessmentSubmitRequest;
import com.example.advisor.client.dto.ClientRiskQuestionnaireResponse;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.CustomerKycOption;
import com.example.advisor.customer.entity.CustomerKycQuestion;
import com.example.advisor.customer.mapper.CustomerKycOptionMapper;
import com.example.advisor.customer.mapper.CustomerKycQuestionMapper;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import com.example.advisor.customer.service.CustomerKycService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClientRiskAssessmentServiceImplTest {

    private static final String AUTHORIZATION = "Bearer client-token";
    private static final LocalDateTime EFFECTIVE_FROM = LocalDateTime.of(2026, 1, 1, 0, 0);

    private ClientIdentityResolver clientIdentityResolver;
    private CustomerKycQuestionMapper questionMapper;
    private CustomerKycOptionMapper optionMapper;
    private CustomerRiskAssessmentMapper assessmentMapper;
    private AiRiskContextService riskContextService;
    private CustomerKycService customerKycService;
    private ClientRiskAssessmentServiceImpl service;

    @BeforeEach
    void setUp() {
        clientIdentityResolver = mock(ClientIdentityResolver.class);
        questionMapper = mock(CustomerKycQuestionMapper.class);
        optionMapper = mock(CustomerKycOptionMapper.class);
        assessmentMapper = mock(CustomerRiskAssessmentMapper.class);
        riskContextService = mock(AiRiskContextService.class);
        customerKycService = mock(CustomerKycService.class);
        service = new ClientRiskAssessmentServiceImpl(
                clientIdentityResolver,
                customerKycService,
                questionMapper,
                optionMapper,
                assessmentMapper,
                riskContextService);
        when(clientIdentityResolver.requireClient(AUTHORIZATION)).thenReturn(AuthenticatedClient.builder()
                .customerId(1L)
                .customerNo("CUST20260001")
                .build());
    }

    @Test
    void currentQuestionnaireReturnsFormalChineseQuestionnaireAndFiltersE2EData() {
        CustomerKycQuestion e2eQuestion = question(
                1L,
                "E2E_TRADE_KYC_Q",
                "E2E risk question",
                "E2E_TEST_QUESTIONNAIRE",
                1,
                true,
                "ACTIVE",
                1);
        CustomerKycQuestion oldFormalQuestion = question(
                2L,
                "RISK_ASSESSMENT_OLD_Q_001",
                "旧版问题",
                "RISK_ASSESSMENT_FORMAL_2025",
                1,
                false,
                "ACTIVE",
                1);
        CustomerKycQuestion currentQuestion1 = question(
                3L,
                "RISK_ASSESSMENT_Q_001",
                "您的投资经验更接近以下哪一项？",
                "RISK_ASSESSMENT_FORMAL_2026",
                2,
                false,
                "ACTIVE",
                1);
        CustomerKycQuestion currentQuestion2 = question(
                4L,
                "RISK_ASSESSMENT_Q_002",
                "您能够接受的投资期限通常是多久？",
                "RISK_ASSESSMENT_FORMAL_2026",
                2,
                false,
                "ACTIVE",
                2);
        when(questionMapper.selectList(any())).thenReturn(List.of(e2eQuestion, oldFormalQuestion, currentQuestion2, currentQuestion1));
        when(optionMapper.selectList(any())).thenReturn(List.of(option(31L, 3L), option(41L, 4L)));

        ClientRiskQuestionnaireResponse response = service.currentQuestionnaire(AUTHORIZATION);

        assertThat(response.getQuestionnaireId()).isEqualTo("RISK_ASSESSMENT_FORMAL_2026");
        assertThat(response.getTitle()).isEqualTo("客户风险承受能力问卷");
        assertThat(response.getQuestions()).hasSize(2);
        assertThat(response.getQuestions())
                .extracting(ClientRiskQuestionnaireResponse.QuestionItem::getQuestionText)
                .containsExactly("您的投资经验更接近以下哪一项？", "您能够接受的投资期限通常是多久？");
        assertThat(response.getQuestions())
                .extracting(ClientRiskQuestionnaireResponse.QuestionItem::getQuestionText)
                .doesNotContain("E2E risk question");
    }

    @Test
    void currentQuestionnaireRejectsAmbiguousCurrentQuestionnaires() {
        CustomerKycQuestion left = question(
                5L,
                "RISK_ASSESSMENT_A_Q_001",
                "正式问卷 A",
                "RISK_ASSESSMENT_FORMAL_A",
                1,
                false,
                "ACTIVE",
                1);
        CustomerKycQuestion right = question(
                6L,
                "RISK_ASSESSMENT_B_Q_001",
                "正式问卷 B",
                "RISK_ASSESSMENT_FORMAL_B",
                1,
                false,
                "ACTIVE",
                1);
        when(questionMapper.selectList(any())).thenReturn(List.of(left, right));

        assertThatThrownBy(() -> service.currentQuestionnaire(AUTHORIZATION))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("存在多个当前有效风险问卷");
    }

    @Test
    void submitRejectsMissingAnswerBeforeCallingBackendSubmit() {
        CustomerKycQuestion currentQuestion1 = question(
                7L,
                "RISK_ASSESSMENT_Q_001",
                "您的投资经验更接近以下哪一项？",
                "RISK_ASSESSMENT_FORMAL_2026",
                1,
                false,
                "ACTIVE",
                1);
        CustomerKycQuestion currentQuestion2 = question(
                8L,
                "RISK_ASSESSMENT_Q_002",
                "您能够接受的投资期限通常是多久？",
                "RISK_ASSESSMENT_FORMAL_2026",
                1,
                false,
                "ACTIVE",
                2);
        when(questionMapper.selectList(any())).thenReturn(List.of(currentQuestion1, currentQuestion2));
        ClientRiskAssessmentSubmitRequest request = new ClientRiskAssessmentSubmitRequest();
        ClientRiskAssessmentSubmitRequest.AnswerItem answer = new ClientRiskAssessmentSubmitRequest.AnswerItem();
        answer.setQuestionId(7L);
        answer.setOptionId(71L);
        request.setAnswers(List.of(answer));

        assertThatThrownBy(() -> service.submit(AUTHORIZATION, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请完成全部风险测评题目");
    }

    @Test
    void latestUsesUnifiedFormalValidRiskContext() {
        AiRiskContext context = new AiRiskContext();
        context.setAssessmentId(202L);
        context.setQuestionnaireId("RISK_ASSESSMENT_FORMAL_2026");
        context.setRiskLevel("HIGH");
        context.setRiskLevelLabel("高风险");
        context.setTotalScore(new BigDecimal("92.000000"));
        context.setAssessedAt(LocalDateTime.of(2026, 6, 18, 19, 55, 29));
        context.setValidUntil(LocalDateTime.of(2027, 6, 18, 19, 55, 29));
        context.setStatus("VALID");
        context.setValid(true);
        when(riskContextService.latestFormalValid(1L)).thenReturn(Optional.of(context));

        ClientRiskAssessmentResponse response = service.latest(AUTHORIZATION);

        assertThat(response.getAssessmentId()).isEqualTo(202L);
        assertThat(response.getRiskLevel()).isEqualTo("HIGH");
        assertThat(response.getRiskLevelLabel()).isEqualTo("高风险");
        assertThat(response.getTotalScore()).isEqualByComparingTo("92.000000");
        assertThat(response.getValid()).isTrue();
    }

    private CustomerKycQuestion question(
            Long id,
            String questionCode,
            String questionText,
            String questionnaireCode,
            Integer questionnaireVersion,
            Boolean testData,
            String status,
            Integer sortNo) {
        CustomerKycQuestion question = new CustomerKycQuestion();
        question.setId(id);
        question.setQuestionnaireCode(questionnaireCode);
        question.setQuestionnaireTitle("客户风险承受能力问卷");
        question.setQuestionnaireVersion(questionnaireVersion);
        question.setEffectiveFrom(EFFECTIVE_FROM);
        question.setTestData(testData);
        question.setQuestionCode(questionCode);
        question.setQuestionText(questionText);
        question.setQuestionType("SINGLE");
        question.setSortNo(sortNo);
        question.setStatus(status);
        return question;
    }

    private CustomerKycOption option(Long id, Long questionId) {
        CustomerKycOption option = new CustomerKycOption();
        option.setId(id);
        option.setQuestionId(questionId);
        option.setOptionCode("OPTION_" + id);
        option.setOptionText("测试选项");
        option.setScore(BigDecimal.TEN);
        option.setSortNo(1);
        option.setStatus("ACTIVE");
        return option;
    }
}
