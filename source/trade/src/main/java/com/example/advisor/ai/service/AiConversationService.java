package com.example.advisor.ai.service;

import com.example.advisor.ai.dto.AiConversationDetailResponse;
import com.example.advisor.ai.dto.AiConversationSummaryResponse;
import com.example.advisor.common.api.PageResult;

public interface AiConversationService {

    PageResult<AiConversationSummaryResponse> list(String authorization, int pageNo, int pageSize);

    AiConversationDetailResponse detail(String authorization, String conversationId);
}
