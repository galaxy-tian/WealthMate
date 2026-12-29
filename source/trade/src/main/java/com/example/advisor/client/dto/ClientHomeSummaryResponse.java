package com.example.advisor.client.dto;

import lombok.Data;

@Data
public class ClientHomeSummaryResponse {

    private String customerName;
    private String mobileMasked;
    private ClientAssetSummaryResponse assetSummary = new ClientAssetSummaryResponse();
    private long positionCount;
    private long processingOrderCount;
    private long unreadMessageCount;
}
