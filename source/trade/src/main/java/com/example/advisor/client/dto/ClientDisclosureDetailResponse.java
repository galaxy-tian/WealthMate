package com.example.advisor.client.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientDisclosureDetailResponse {

    private Long disclosureId;
    private String disclosureNo;
    private String title;
    private Long productId;
    private String productName;
    private String disclosureType;
    private String disclosureTypeLabel;
    private String summary;
    private String content;
    private LocalDateTime publishTime;
    private LocalDate effectiveDate;
    private String riskLevel;
    private String riskLevelLabel;
    private String fileUrl;
    private Boolean read;
    private Boolean important;
    private String visibilityScopeLabel;
    private List<String> relatedHoldings = new ArrayList<>();
    private List<String> relatedRebalances = new ArrayList<>();
    private Long previousId;
    private String previousTitle;
    private Long nextId;
    private String nextTitle;
}
