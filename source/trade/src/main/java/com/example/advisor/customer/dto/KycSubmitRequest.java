package com.example.advisor.customer.dto;

import lombok.Data;

import java.util.List;

@Data
public class KycSubmitRequest {

    private Long customerId;
    private List<AnswerItem> answers;

    @Data
    public static class AnswerItem {

        private Long questionId;
        private Long optionId;
        private String answerText;
    }
}
