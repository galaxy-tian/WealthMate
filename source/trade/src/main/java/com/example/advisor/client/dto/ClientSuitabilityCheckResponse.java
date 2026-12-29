package com.example.advisor.client.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientSuitabilityCheckResponse {

    private Long checkId;
    private Long productId;
    private String productName;
    private String tradeScene;
    private Boolean passed;
    private Boolean allowTrade;
    private String customerRiskLevel;
    private String customerRiskLevelLabel;
    private String productRiskLevel;
    private String productRiskLevelLabel;
    private Boolean riskMatched;
    private Boolean assessmentValid;
    private LocalDateTime assessmentExpireTime;
    private List<ClientAgreementResponse> missingAgreements = new ArrayList<>();
    private List<String> blockingReasons = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
}
