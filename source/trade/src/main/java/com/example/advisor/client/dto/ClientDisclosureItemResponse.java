package com.example.advisor.client.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ClientDisclosureItemResponse {

    private Long disclosureId;
    private String disclosureNo;
    private String title;
    private String summary;
    private String disclosureType;
    private String disclosureTypeLabel;
    private Long productId;
    private String productName;
    private LocalDateTime publishTime;
    private Boolean read;
    private String readStatus;
    private String readStatusLabel;
    private Boolean important;
    private String visibilityScope;
    private String visibilityScopeLabel;
}
