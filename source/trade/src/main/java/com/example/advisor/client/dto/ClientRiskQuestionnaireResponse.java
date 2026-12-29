package com.example.advisor.client.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ClientRiskQuestionnaireResponse {

    private String questionnaireId = "CURRENT";
    private String title = "客户风险承受能力问卷";
    private String status = "ACTIVE";
    private List<QuestionItem> questions = new ArrayList<>();

    @Data
    public static class QuestionItem {
        private Long questionId;
        private String questionCode;
        private String questionText;
        private String questionType;
        private Integer sortNo;
        private List<OptionItem> options = new ArrayList<>();
    }

    @Data
    public static class OptionItem {
        private Long optionId;
        private String optionCode;
        private String optionText;
        private Integer sortNo;
    }
}
