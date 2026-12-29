package com.example.advisor.ai.service;

import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;

public interface PortfolioDiagnosisService {

    PortfolioDiagnosisResponse diagnose(String authorization);

    PortfolioDiagnosisResponse diagnose(AuthenticatedClient client);
}
