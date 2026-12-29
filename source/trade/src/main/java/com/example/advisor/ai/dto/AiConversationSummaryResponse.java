package com.example.advisor.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AiConversationSummaryResponse {

    private String conversationId;
    private String title;
    private String scene;
    private String lastMessageSummary;
    private LocalDateTime updateTime;
}
