package com.example.advisor.ai.service;

import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.auth.dto.AuthenticatedClient;

public interface AiAdvisoryAnalysisService {

    AdvisorySceneAnalysis analyze(AiChatScene scene, AuthenticatedClient client, AiChatRequest request);
}
