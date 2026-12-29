package com.example.advisor.ai.client;

import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;

public interface DifyChatClient {

    DifyChatResponse chat(DifyChatRequest request);

    void stream(DifyChatRequest request, DifyStreamListener listener);
}
