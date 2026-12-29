package com.example.advisor.ai.dto;

import com.example.advisor.ai.enums.AiChatScene;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class AiChatResponse {

    private String answer;
    private String conversationId;
    private String messageId;
    private AiChatScene scene;
    private PortfolioDiagnosisResponse diagnosis;
    private Object analysis;
    private AiContextSummary contextSummary;
    private java.util.List<String> suggestions;
    private String dataAsOf;
    private String disclaimer;
    private String modelStatus;

    public AiChatResponse(String answer, String conversationId, String messageId, AiChatScene scene,
                          PortfolioDiagnosisResponse diagnosis) {
        this(answer, conversationId, messageId, scene, diagnosis, null);
    }

    public AiChatResponse(String answer, String conversationId, String messageId, AiChatScene scene,
                          PortfolioDiagnosisResponse diagnosis, Object analysis) {
        this.answer = answer;
        this.conversationId = conversationId;
        this.messageId = messageId;
        this.scene = scene;
        this.diagnosis = diagnosis;
        this.analysis = analysis;
    }

    public AiChatResponse(String answer, String conversationId, String messageId) {
        this.answer = answer;
        this.conversationId = conversationId;
        this.messageId = messageId;
    }
}
