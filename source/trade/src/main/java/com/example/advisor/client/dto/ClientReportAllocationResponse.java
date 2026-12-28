package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ClientReportAllocationResponse {

    private LocalDate allocationDate;
    private String snapshotType;
    private String snapshotTypeLabel;
    private String assetType;
    private String assetTypeLabel;
    private BigDecimal assetRatio;
    private BigDecimal assetValue;
}
