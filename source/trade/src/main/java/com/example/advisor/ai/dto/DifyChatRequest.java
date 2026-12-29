package com.example.advisor.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class DifyChatRequest {

    private Map<String, Object> inputs;

    private String query;

    @JsonProperty("response_mode")
    private String responseMode;

    @JsonProperty("conversation_id")
    private String conversationId;

    @JsonProperty("auto_generate_name")
    private boolean autoGenerateName;

    private String user;
}
