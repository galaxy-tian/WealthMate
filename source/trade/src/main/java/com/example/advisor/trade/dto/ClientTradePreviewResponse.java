package com.example.advisor.trade.dto;

import com.example.advisor.client.dto.ClientAgreementResponse;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientTradePreviewResponse {
    private Integer ruleRevision;
    private com.example.advisor.trade.service.impl.TradeCalendar.Plan schedule;
    private final List<String> notices = new ArrayList<>();
    private final java.util.Map<Long,BigDecimal> componentRates = new java.util.LinkedHashMap<>();
    private final java.util.Map<Long,BigDecimal> componentFees = new java.util.LinkedHashMap<>();

    private String tradeType;
    private Long productId;
    private String productName;
    private String productRiskLevel;
    private String productRiskLevelLabel;
    private Long customerId;
    private String customerNo;
    private String customerName;
    private Long accountId;
    private String accountNo;
    private String accountName;
    private String accountDisplayName;
    private Long positionId;
    private BigDecimal amount;
    private BigDecimal shares;
    private BigDecimal availableCash;
    private BigDecimal availableShare;
    private Boolean appendPurchase;
    private BigDecimal holdingShare;
    private BigDecimal pendingShare;
    private BigDecimal referenceNav;
    private java.time.LocalDate navDate;
    private List<Allocation> allocations = new ArrayList<>();
    public record Allocation(Long fundId, String fundCode, String fundName, BigDecimal amount, BigDecimal shares) {}
    private BigDecimal minBuyAmount;
    private BigDecimal minAppendAmount;
    private BigDecimal minRedeemAmount;
    private BigDecimal feeRate;
    private BigDecimal originalFeeRate;
    private BigDecimal discountedFeeRate;
    private Boolean feeWaived;
    private String feeDescription;
    private BigDecimal estimatedFee;
    private BigDecimal estimatedConfirmAmount;
    private BigDecimal estimatedTotalDebit;
    private String estimatedProcessTime;
    private Boolean suitabilityPassed;
    private LocalDateTime suitabilityCheckedAt;
    private LocalDateTime suitabilityExpireAt;
    private Boolean agreementsSigned;
    private LocalDateTime agreementSignedAt;
    private Boolean identityVerified;
    private LocalDateTime identityVerifiedAt;
    private Boolean allowSubmit;
    private List<ClientAgreementResponse> missingAgreements = new ArrayList<>();
    private List<String> blockingReasons = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
}
