package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientAssetSummaryResponse {

    private Long accountId;
    private String accountNoMasked;
    private String customerName;
    private String status;
    private String statusLabel;
    private BigDecimal totalAsset = BigDecimal.ZERO;
    private BigDecimal availableCash = BigDecimal.ZERO;
    private BigDecimal yesterdayIncome = BigDecimal.ZERO;
    private BigDecimal accumulatedIncome = BigDecimal.ZERO;
    private BigDecimal fundAsset = BigDecimal.ZERO;
    private BigDecimal portfolioAsset = BigDecimal.ZERO;
    private BigDecimal cashAsset = BigDecimal.ZERO;
    private BigDecimal inTransit = BigDecimal.ZERO;
    private List<com.example.advisor.trade.service.impl.TradeFunding.Pending> pendingProceeds = new ArrayList<>();
    private BigDecimal otherAsset = BigDecimal.ZERO;
    public record AccountBalance(Long accountId,String maskedNo,LocalDate date,BigDecimal total,BigDecimal cash,BigDecimal holdings) {}
    private List<AccountBalance> balances = new ArrayList<>();
    private Integer accountCount = 0;
    private Integer coveredAccounts = 0;
    private String valuationNotice;
    private LocalDate assetDate;
    private LocalDateTime updatedAt;
    private List<ClientAssetAllocationResponse> allocations = new ArrayList<>();
    private List<ClientAssetTrendPointResponse> trends = new ArrayList<>();
}
