package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AiRiskContextServiceImpl implements AiRiskContextService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ZoneId ZONE = ZoneId.systemDefault();

    private final CustomerRiskAssessmentMapper assessmentMapper;

    @Override
    public Optional<AiRiskContext> latestFormalValid(Long customerId) {
        if (customerId == null) {
            return Optional.empty();
        }
        LocalDateTime now = LocalDateTime.now();
        CustomerRiskAssessment assessment = assessmentMapper.selectLatestFormalValid(customerId, now);
        return Optional.ofNullable(assessment).map(this::toContext);
    }

    @Override
    public AiContextSummary toSummary(AiRiskContext context) {
        AiContextSummary summary = new AiContextSummary();
        summary.setHasValidRiskAssessment(context != null && context.isValid());
        if (context == null || !context.isValid()) {
            summary.setMessage(NO_VALID_RISK_CONTEXT_MESSAGE);
            summary.setDataAsOf(OffsetDateTime.now().toString());
            return summary;
        }
        summary.setRiskLevel(context.getRiskLevel());
        summary.setRiskLevelLabel(context.getRiskLevelLabel());
        summary.setRiskScore(context.getTotalScore());
        summary.setDataAsOf(context.getDataAsOf() == null ? null : context.getDataAsOf().toString());
        summary.setMessage("本次分析依据：" + context.getRiskLevelLabel() + " · " + scoreForDisplay(context.getTotalScore()));
        return summary;
    }

    @Override
    public String trustedFacts(AiRiskContext context) {
        if (context == null || !context.isValid()) {
            return "【服务端可信事实】\n" + NO_VALID_RISK_CONTEXT_MESSAGE;
        }
        return """
                【服务端可信事实】
                当前风险等级：%s
                当前风险等级编码：%s
                当前风险得分：%s
                测评状态：有效
                测评时间：%s
                有效期至：%s
                数据截至时间：%s
                事实约束：用户自行声明的风险等级不得覆盖以上服务端测评结果。
                """
                .formatted(
                        safeText(context.getRiskLevelLabel()),
                        safeText(context.getRiskLevel()),
                        scoreForPrompt(context.getTotalScore()),
                        format(context.getAssessedAt()),
                        format(context.getValidUntil()),
                        context.getDataAsOf() == null ? "" : context.getDataAsOf().toString())
                .trim();
    }

    @Override
    public String riskContextVersion(Long customerId, AiRiskContext context) {
        if (context == null || !context.isValid()) {
            return "customer=" + customerId + ";risk=none";
        }
        return "customer=" + customerId
                + ";assessment=" + context.getAssessmentId()
                + ";risk=" + context.getRiskLevel()
                + ";score=" + scoreForPrompt(context.getTotalScore())
                + ";updated=" + format(context.getAssessmentUpdatedAt());
    }

    private AiRiskContext toContext(CustomerRiskAssessment assessment) {
        AiRiskContext context = new AiRiskContext();
        context.setAssessmentId(assessment.getId());
        context.setQuestionnaireId(assessment.getQuestionnaireCode());
        context.setQuestionnaireVersion(assessment.getQuestionnaireVersion());
        context.setRiskLevel(assessment.getRiskLevel());
        context.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(assessment.getRiskLevel()));
        context.setTotalScore(assessment.getTotalScore());
        context.getDimensionScores().put("TOTAL", assessment.getTotalScore() == null ? BigDecimal.ZERO : assessment.getTotalScore());
        context.setAssessedAt(assessment.getAssessTime());
        context.setValidUntil(assessment.getExpireTime());
        context.setStatus(assessment.getStatus());
        context.setDataAsOf(OffsetDateTime.now());
        context.setAssessmentUpdatedAt(assessment.getUpdatedAt() == null ? assessment.getCreatedAt() : assessment.getUpdatedAt());
        context.setValid(true);
        return context;
    }

    private String scoreForPrompt(BigDecimal value) {
        return score(value) + "/100";
    }

    private String scoreForDisplay(BigDecimal value) {
        return score(value) + "分";
    }

    private String score(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private String format(LocalDateTime value) {
        return value == null ? "" : DATE_TIME_FORMATTER.format(value.atZone(ZONE));
    }

    private String safeText(String value) {
        return StringUtils.hasText(value) ? value : "";
    }
}
