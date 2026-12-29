package com.example.advisor.ai.service;

import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiRiskContext;

import java.util.Optional;

public interface AiRiskContextService {

    String NO_VALID_RISK_CONTEXT_MESSAGE = "当前没有有效风险测评，无法基于真实风险等级进行解读。";

    Optional<AiRiskContext> latestFormalValid(Long customerId);

    AiContextSummary toSummary(AiRiskContext context);

    String trustedFacts(AiRiskContext context);

    String riskContextVersion(Long customerId, AiRiskContext context);
}
