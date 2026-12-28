package com.example.advisor.client.dto;

import lombok.Data;

@Data
public class ClientProfileSummaryResponse {

    private Long customerId;
    private String customerStatus, assessmentStatus;
    private java.math.BigDecimal openingCash;
    private String customerName;
    private String customerNoMasked;
    private String mobileMasked;
    private String riskLevel;
    private String riskLevelLabel;
    private ClientAssetSummaryResponse assetSummary = new ClientAssetSummaryResponse();
    private long positionCount;
    private long orderCount;
    private long processingOrderCount;
    private long unreadMessageCount;
}
