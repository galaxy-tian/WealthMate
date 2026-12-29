package com.example.advisor.ai.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AiAnalysisResponse {

    private String title;
    private String summary;
    private List<String> strengths = new ArrayList<>();
    private List<String> risks = new ArrayList<>();
    private List<String> concentrationIssues = new ArrayList<>();
    private List<String> allocationObservations = new ArrayList<>();
    private List<String> actionSuggestions = new ArrayList<>();
    private List<String> commonPoints = new ArrayList<>();
    private List<String> differences = new ArrayList<>();
    private List<String> riskComparison = new ArrayList<>();
    private List<String> costComparison = new ArrayList<>();
    private List<String> suitableFor = new ArrayList<>();
    private List<String> cautions = new ArrayList<>();
    private String riskLevel;
    private String dataAsOf;
    private String disclaimer;
    private String modelStatus;
    private String conversationId;
    private String messageId;
    private AiContextSummary contextSummary;
}
