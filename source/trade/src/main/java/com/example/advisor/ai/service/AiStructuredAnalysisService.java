package com.example.advisor.ai.service;

import com.example.advisor.ai.dto.AiAnalysisResponse;
import com.example.advisor.ai.dto.AiProductComparisonRequest;

public interface AiStructuredAnalysisService {

    AiAnalysisResponse portfolioDiagnosis(String authorization, String clientRequestId);

    AiAnalysisResponse riskExplanation(String authorization, String clientRequestId);

    AiAnalysisResponse allocationAdvice(String authorization, String clientRequestId);

    AiAnalysisResponse productComparison(String authorization, AiProductComparisonRequest request);
}
