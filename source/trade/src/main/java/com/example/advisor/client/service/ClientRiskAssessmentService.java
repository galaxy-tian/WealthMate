package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientRiskAssessmentResponse;
import com.example.advisor.client.dto.ClientRiskAssessmentSubmitRequest;
import com.example.advisor.client.dto.ClientRiskQuestionnaireResponse;

public interface ClientRiskAssessmentService {

    ClientRiskQuestionnaireResponse currentQuestionnaire(String authorization);

    ClientRiskAssessmentResponse latest(String authorization);

    ClientRiskAssessmentResponse submit(String authorization, ClientRiskAssessmentSubmitRequest request);

    ClientRiskAssessmentResponse detail(String authorization, Long assessmentId);
}
