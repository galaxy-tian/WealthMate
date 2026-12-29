package com.example.advisor.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class AiConversationDetailResponse {

    private String conversationId;
    private String title;
    private String scene;
    private LocalDateTime updateTime;
    private List<AiMessageResponse> messages = new ArrayList<>();
}
