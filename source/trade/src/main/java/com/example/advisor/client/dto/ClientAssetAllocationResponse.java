package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientAssetAllocationResponse {

    private String assetType;
    private String assetTypeLabel;
    private BigDecimal amount = BigDecimal.ZERO;
    private BigDecimal ratio = BigDecimal.ZERO;
}
