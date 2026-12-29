package com.example.advisor.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AiMessageResponse {

    private String messageId;
    private String role;
    private String scene;
    private String content;
    private String modelStatus;
    private LocalDateTime createTime;
}
