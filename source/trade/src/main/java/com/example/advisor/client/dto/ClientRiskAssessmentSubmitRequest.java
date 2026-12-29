package com.example.advisor.client.dto;

import lombok.Data;

import java.util.List;

@Data
public class ClientRiskAssessmentSubmitRequest {

    private List<AnswerItem> answers;

    @Data
    public static class AnswerItem {
        private Long questionId;
        private Long optionId;
        private String answerText;
    }
}
