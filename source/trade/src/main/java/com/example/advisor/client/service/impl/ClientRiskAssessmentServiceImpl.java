package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientRiskAssessmentResponse;
import com.example.advisor.client.dto.ClientRiskAssessmentSubmitRequest;
import com.example.advisor.client.dto.ClientRiskQuestionnaireResponse;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.client.service.ClientRiskAssessmentService;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.dto.KycSubmitRequest;
import com.example.advisor.customer.entity.CustomerKycOption;
import com.example.advisor.customer.entity.CustomerKycQuestion;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerKycOptionMapper;
import com.example.advisor.customer.mapper.CustomerKycQuestionMapper;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import com.example.advisor.customer.service.CustomerKycService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClientRiskAssessmentServiceImpl implements ClientRiskAssessmentService {

    private static final String FORMAL_QUESTIONNAIRE_PREFIX = "RISK_ASSESSMENT_";

    private final ClientIdentityResolver clientIdentityResolver;
    private final CustomerKycService customerKycService;
    private final CustomerKycQuestionMapper questionMapper;
    private final CustomerKycOptionMapper optionMapper;
    private final CustomerRiskAssessmentMapper assessmentMapper;
    private final AiRiskContextService riskContextService;

    @Override
    public ClientRiskQuestionnaireResponse currentQuestionnaire(String authorization) {
        clientIdentityResolver.requireClient(authorization);
        List<CustomerKycQuestion> questions = activeQuestions();
        if (questions.isEmpty()) {
            throw new BusinessException(404, "当前没有可用风险测评问卷");
        }
        ClientRiskQuestionnaireResponse response = new ClientRiskQuestionnaireResponse();
        CustomerKycQuestion firstQuestion = questions.get(0);
        response.setQuestionnaireId(firstQuestion.getQuestionnaireCode());
        if (StringUtils.hasText(firstQuestion.getQuestionnaireTitle())) {
            response.setTitle(firstQuestion.getQuestionnaireTitle());
        }
        for (CustomerKycQuestion question : questions) {
            ClientRiskQuestionnaireResponse.QuestionItem item = new ClientRiskQuestionnaireResponse.QuestionItem();
            item.setQuestionId(question.getId());
            item.setQuestionCode(question.getQuestionCode());
            item.setQuestionText(question.getQuestionText());
            item.setQuestionType(question.getQuestionType());
            item.setSortNo(question.getSortNo());
            optionMapper.selectList(new LambdaQueryWrapper<CustomerKycOption>()
                            .eq(CustomerKycOption::getQuestionId, question.getId())
                            .eq(CustomerKycOption::getStatus, "ACTIVE")
                            .orderByAsc(CustomerKycOption::getSortNo)
                            .orderByAsc(CustomerKycOption::getId))
                    .forEach(option -> {
                        ClientRiskQuestionnaireResponse.OptionItem optionItem = new ClientRiskQuestionnaireResponse.OptionItem();
                        optionItem.setOptionId(option.getId());
                        optionItem.setOptionCode(option.getOptionCode());
                        optionItem.setOptionText(option.getOptionText());
                        optionItem.setSortNo(option.getSortNo());
                        item.getOptions().add(optionItem);
                    });
            response.getQuestions().add(item);
        }
        return response;
    }

    @Override
    public ClientRiskAssessmentResponse latest(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        AiRiskContext context = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
        if (context == null) {
            throw new BusinessException(404, "尚未完成风险测评");
        }
        return toResponse(context);
    }

    @Override
    public ClientRiskAssessmentResponse submit(String authorization, ClientRiskAssessmentSubmitRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || CollectionUtils.isEmpty(request.getAnswers())) {
            throw new BusinessException(400, "请完成全部风险测评题目");
        }
        validateAnswers(request);
        KycSubmitRequest submitRequest = new KycSubmitRequest();
        submitRequest.setCustomerId(client.getCustomerId());
        submitRequest.setAnswers(request.getAnswers().stream().map(item -> {
            KycSubmitRequest.AnswerItem answer = new KycSubmitRequest.AnswerItem();
            answer.setQuestionId(item.getQuestionId());
            answer.setOptionId(item.getOptionId());
            answer.setAnswerText(item.getAnswerText());
            return answer;
        }).toList());
        return toResponse(customerKycService.submitAssessment(submitRequest));
    }

    @Override
    public ClientRiskAssessmentResponse detail(String authorization, Long assessmentId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        CustomerRiskAssessment assessment = assessmentMapper.selectById(assessmentId);
        if (assessment == null || !Objects.equals(assessment.getCustomerId(), client.getCustomerId())) {
            throw new BusinessException(404, "风险测评结果不存在或无权查看");
        }
        return toResponse(assessment);
    }

    private void validateAnswers(ClientRiskAssessmentSubmitRequest request) {
        List<CustomerKycQuestion> questions = activeQuestions();
        Map<Long, CustomerKycQuestion> questionMap = questions.stream()
                .collect(Collectors.toMap(CustomerKycQuestion::getId, Function.identity()));
        Set<Long> answeredQuestionIds = request.getAnswers().stream()
                .map(ClientRiskAssessmentSubmitRequest.AnswerItem::getQuestionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!answeredQuestionIds.containsAll(questionMap.keySet())) {
            throw new BusinessException(400, "请完成全部风险测评题目");
        }
        for (ClientRiskAssessmentSubmitRequest.AnswerItem answer : request.getAnswers()) {
            if (answer.getQuestionId() == null || !questionMap.containsKey(answer.getQuestionId())) {
                throw new BusinessException(400, "风险测评题目无效");
            }
            CustomerKycQuestion question = questionMap.get(answer.getQuestionId());
            if ("SINGLE".equals(ClientLabelSupport.normalize(question.getQuestionType())) && answer.getOptionId() == null) {
                throw new BusinessException(400, "请选择风险测评选项");
            }
            if (answer.getOptionId() != null) {
                CustomerKycOption option = optionMapper.selectById(answer.getOptionId());
                if (option == null
                        || !Objects.equals(option.getQuestionId(), answer.getQuestionId())
                        || !"ACTIVE".equals(ClientLabelSupport.normalize(option.getStatus()))) {
                    throw new BusinessException(400, "风险测评选项无效");
                }
            } else if (!StringUtils.hasText(answer.getAnswerText())) {
                throw new BusinessException(400, "请填写风险测评答案");
            }
        }
    }

    private List<CustomerKycQuestion> activeQuestions() {
        LocalDateTime now = LocalDateTime.now();
        List<CustomerKycQuestion> candidates = questionMapper.selectList(new LambdaQueryWrapper<CustomerKycQuestion>()
                .eq(CustomerKycQuestion::getStatus, "ACTIVE")
                .eq(CustomerKycQuestion::getTestData, false)
                .likeRight(CustomerKycQuestion::getQuestionnaireCode, FORMAL_QUESTIONNAIRE_PREFIX)
                .le(CustomerKycQuestion::getEffectiveFrom, now)
                .and(query -> query.isNull(CustomerKycQuestion::getEffectiveTo)
                        .or()
                        .gt(CustomerKycQuestion::getEffectiveTo, now))
                .orderByDesc(CustomerKycQuestion::getQuestionnaireVersion)
                .orderByDesc(CustomerKycQuestion::getEffectiveFrom)
                .orderByAsc(CustomerKycQuestion::getQuestionnaireCode)
                .orderByAsc(CustomerKycQuestion::getSortNo)
                .orderByAsc(CustomerKycQuestion::getId));
        List<CustomerKycQuestion> eligible = candidates.stream()
                .filter(question -> isCurrentFormalQuestion(question, now))
                .toList();
        if (eligible.isEmpty()) {
            return List.of();
        }
        QuestionnaireKey key = resolveCurrentQuestionnaire(eligible);
        return eligible.stream()
                .filter(question -> key.matches(question))
                .sorted(Comparator.comparing(CustomerKycQuestion::getSortNo, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(CustomerKycQuestion::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();
    }

    private boolean isCurrentFormalQuestion(CustomerKycQuestion question, LocalDateTime now) {
        if (question == null) {
            return false;
        }
        String questionnaireCode = question.getQuestionnaireCode();
        LocalDateTime effectiveFrom = question.getEffectiveFrom();
        LocalDateTime effectiveTo = question.getEffectiveTo();
        return "ACTIVE".equals(ClientLabelSupport.normalize(question.getStatus()))
                && !Boolean.TRUE.equals(question.getTestData())
                && StringUtils.hasText(questionnaireCode)
                && questionnaireCode.startsWith(FORMAL_QUESTIONNAIRE_PREFIX)
                && question.getQuestionnaireVersion() != null
                && question.getQuestionnaireVersion() > 0
                && effectiveFrom != null
                && !effectiveFrom.isAfter(now)
                && (effectiveTo == null || effectiveTo.isAfter(now));
    }

    private QuestionnaireKey resolveCurrentQuestionnaire(List<CustomerKycQuestion> questions) {
        List<QuestionnaireKey> keys = questions.stream()
                .map(QuestionnaireKey::from)
                .distinct()
                .sorted((left, right) -> {
                    int version = right.version().compareTo(left.version());
                    if (version != 0) {
                        return version;
                    }
                    int effective = right.effectiveFrom().compareTo(left.effectiveFrom());
                    if (effective != 0) {
                        return effective;
                    }
                    return left.code().compareTo(right.code());
                })
                .toList();
        QuestionnaireKey current = keys.get(0);
        List<QuestionnaireKey> sameRank = keys.stream()
                .filter(key -> key.version().equals(current.version())
                        && key.effectiveFrom().equals(current.effectiveFrom()))
                .toList();
        if (sameRank.size() > 1) {
            log.error("Multiple formal current risk questionnaires found: {}", sameRank);
            throw new BusinessException(409, "存在多个当前有效风险问卷，无法确定唯一版本");
        }
        return current;
    }

    private ClientRiskAssessmentResponse toResponse(CustomerRiskAssessment assessment) {
        ClientRiskAssessmentResponse response = new ClientRiskAssessmentResponse();
        response.setAssessmentId(assessment.getId());
        response.setBatchNo(assessment.getBatchNo());
        response.setTotalScore(assessment.getTotalScore());
        response.setRiskLevel(assessment.getRiskLevel());
        response.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(assessment.getRiskLevel()));
        response.setAssessTime(assessment.getAssessTime());
        response.setExpireTime(assessment.getExpireTime());
        response.setStatus(assessment.getStatus());
        response.setValid("VALID".equals(ClientLabelSupport.normalize(assessment.getStatus()))
                && assessment.getExpireTime() != null
                && assessment.getExpireTime().isAfter(LocalDateTime.now()));
        ClientRiskAssessmentResponse.DimensionScore dimension = new ClientRiskAssessmentResponse.DimensionScore();
        dimension.setDimensionCode("TOTAL");
        dimension.setDimensionName("综合风险承受能力");
        dimension.setScore(assessment.getTotalScore() == null ? BigDecimal.ZERO : assessment.getTotalScore());
        response.getDimensionScores().add(dimension);
        return response;
    }

    private ClientRiskAssessmentResponse toResponse(AiRiskContext context) {
        ClientRiskAssessmentResponse response = new ClientRiskAssessmentResponse();
        response.setAssessmentId(context.getAssessmentId());
        response.setTotalScore(context.getTotalScore());
        response.setRiskLevel(context.getRiskLevel());
        response.setRiskLevelLabel(context.getRiskLevelLabel());
        response.setAssessTime(context.getAssessedAt());
        response.setExpireTime(context.getValidUntil());
        response.setStatus(context.getStatus());
        response.setValid(context.isValid());
        ClientRiskAssessmentResponse.DimensionScore dimension = new ClientRiskAssessmentResponse.DimensionScore();
        dimension.setDimensionCode("TOTAL");
        dimension.setDimensionName("综合风险承受能力");
        dimension.setScore(context.getTotalScore() == null ? BigDecimal.ZERO : context.getTotalScore());
        response.getDimensionScores().add(dimension);
        return response;
    }

    private record QuestionnaireKey(String code, String title, Integer version, LocalDateTime effectiveFrom) {
        static QuestionnaireKey from(CustomerKycQuestion question) {
            return new QuestionnaireKey(
                    question.getQuestionnaireCode(),
                    question.getQuestionnaireTitle(),
                    question.getQuestionnaireVersion(),
                    question.getEffectiveFrom());
        }

        boolean matches(CustomerKycQuestion question) {
            return Objects.equals(code, question.getQuestionnaireCode())
                    && Objects.equals(version, question.getQuestionnaireVersion())
                    && Objects.equals(effectiveFrom, question.getEffectiveFrom());
        }
    }
}
