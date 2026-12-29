package com.example.advisor.ai.service;

import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.AiChatResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AiChatService {

    AiChatResponse chat(String authorization, AiChatRequest request);

    SseEmitter stream(String authorization, AiChatRequest request);
}
