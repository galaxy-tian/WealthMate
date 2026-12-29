package com.example.advisor.portfolio.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

@Data
public class ProductDisclosureResponse {

    private Long disclosureId;
    private Long productId;
    private String disclosureNo;
    private String title;
    private String disclosureType;
    private String summary;
    private String content;
    private String fileUrl;
    private LocalDateTime publishTime;
    private LocalDate effectiveDate;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String creatorName;
    private String status;
    private String visibilityScope;
    private Boolean important;
    private String riskLevel;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime createdAt;
    private java.util.List<Long> targetCustomerIds;
}
