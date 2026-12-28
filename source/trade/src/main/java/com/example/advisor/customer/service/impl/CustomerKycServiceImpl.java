package com.example.advisor.customer.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.dto.KycSubmitRequest;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.entity.CustomerKycAnswer;
import com.example.advisor.customer.entity.CustomerKycOption;
import com.example.advisor.customer.entity.CustomerKycQuestion;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerKycAnswerMapper;
import com.example.advisor.customer.mapper.CustomerKycOptionMapper;
import com.example.advisor.customer.mapper.CustomerKycQuestionMapper;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import com.example.advisor.customer.service.CustomerKycService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomerKycServiceImpl implements CustomerKycService {

    private final CustomerMapper customerMapper;
    private final CustomerKycQuestionMapper questionMapper;
    private final CustomerKycOptionMapper optionMapper;
    private final CustomerKycAnswerMapper answerMapper;
    private final CustomerRiskAssessmentMapper assessmentMapper;

    @Override
    public Long createQuestion(CustomerKycQuestion question) {
        if (!StringUtils.hasText(question.getQuestionCode())) {
            throw new BusinessException(400, "问题编码不能为空");
        }
        if (!StringUtils.hasText(question.getQuestionText())) {
            throw new BusinessException(400, "问题内容不能为空");
        }
        Long exists = questionMapper.selectCount(new LambdaQueryWrapper<CustomerKycQuestion>()
                .eq(CustomerKycQuestion::getQuestionCode, question.getQuestionCode()));
        if (exists > 0) {
            throw new BusinessException(400, "问题编码已存在");
        }
        if (!StringUtils.hasText(question.getQuestionType())) {
            question.setQuestionType("SINGLE");
        }
        if (!StringUtils.hasText(question.getStatus())) {
            question.setStatus("ACTIVE");
        }
        questionMapper.insert(question);
        return question.getId();
    }

    @Override
    public Long createOption(CustomerKycOption option) {
        if (option.getQuestionId() == null || questionMapper.selectById(option.getQuestionId()) == null) {
            throw new BusinessException(404, "KYC问题不存在");
        }
        if (!StringUtils.hasText(option.getOptionCode())) {
            throw new BusinessException(400, "选项编码不能为空");
        }
        if (!StringUtils.hasText(option.getOptionText())) {
            throw new BusinessException(400, "选项内容不能为空");
        }
        if (option.getScore() == null) {
            option.setScore(BigDecimal.ZERO);
        }
        if (!StringUtils.hasText(option.getStatus())) {
            option.setStatus("ACTIVE");
        }
        optionMapper.insert(option);
        return option.getId();
    }

    @Override
    public List<CustomerKycQuestion> listQuestions() {
        return questionMapper.selectList(new LambdaQueryWrapper<CustomerKycQuestion>()
                .eq(CustomerKycQuestion::getStatus, "ACTIVE")
                .orderByAsc(CustomerKycQuestion::getSortNo)
                .orderByAsc(CustomerKycQuestion::getId));
    }

    @Override
    public List<CustomerKycOption> listOptions(Long questionId) {
        return optionMapper.selectList(new LambdaQueryWrapper<CustomerKycOption>()
                .eq(CustomerKycOption::getQuestionId, questionId)
                .eq(CustomerKycOption::getStatus, "ACTIVE")
                .orderByAsc(CustomerKycOption::getSortNo)
                .orderByAsc(CustomerKycOption::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerRiskAssessment submitAssessment(KycSubmitRequest request) {
        if (request.getCustomerId() == null || customerMapper.selectById(request.getCustomerId()) == null) {
            throw new BusinessException(404, "客户不存在");
        }
        if (CollectionUtils.isEmpty(request.getAnswers())) {
            throw new BusinessException(400, "KYC答案不能为空");
        }
        var pending = listQuestions().stream().map(CustomerKycQuestion::getId).collect(java.util.stream.Collectors.toSet());
        if (pending.size() != request.getAnswers().size()) throw new BusinessException(400, "请完成当前问卷的全部题目");
        String batchNo = "KYC" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        BigDecimal totalScore = BigDecimal.ZERO;
        for (KycSubmitRequest.AnswerItem item : request.getAnswers()) {
            if (item == null || !pending.remove(item.getQuestionId()) || item.getOptionId() == null) {
                throw new BusinessException(404, "KYC问题不存在");
            }
            CustomerKycOption option = null;
            if (item.getOptionId() != null) {
                option = optionMapper.selectById(item.getOptionId());
                if (option == null || !item.getQuestionId().equals(option.getQuestionId()) || !"ACTIVE".equals(option.getStatus())) {
                    throw new BusinessException(404, "KYC选项不存在");
                }
                totalScore = totalScore.add(option.getScore() == null ? BigDecimal.ZERO : option.getScore());
            }
            CustomerKycAnswer answer = new CustomerKycAnswer();
            answer.setCustomerId(request.getCustomerId());
            answer.setQuestionId(item.getQuestionId());
            answer.setOptionId(option == null ? null : option.getId());
            answer.setAnswerText(item.getAnswerText());
            answer.setBatchNo(batchNo);
            answerMapper.insert(answer);
        }
        String riskLevel = calculateRiskLevel(totalScore);
        CustomerRiskAssessment assessment = new CustomerRiskAssessment();
        assessment.setCustomerId(request.getCustomerId());
        assessment.setBatchNo(batchNo);
        assessment.setTotalScore(totalScore);
        assessment.setRiskLevel(riskLevel);
        assessment.setAssessTime(LocalDateTime.now());
        assessment.setExpireTime(LocalDateTime.now().plusYears(1));
        assessment.setStatus("VALID");
        assessmentMapper.insert(assessment);
        customerMapper.clearKycDraft(request.getCustomerId());

        Customer customer = new Customer();
        customer.setId(request.getCustomerId());
        customer.setRiskLevel(riskLevel);
        customerMapper.updateById(customer);
        return assessment;
    }

    private String calculateRiskLevel(BigDecimal totalScore) {
        if (totalScore.compareTo(new BigDecimal("30")) < 0) {
            return "LOW";
        }
        if (totalScore.compareTo(new BigDecimal("70")) < 0) {
            return "MEDIUM";
        }
        return "HIGH";
    }
}
