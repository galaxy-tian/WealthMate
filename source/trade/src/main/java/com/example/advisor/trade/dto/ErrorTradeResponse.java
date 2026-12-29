package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ErrorTradeResponse {
    private RetrySummary retrySummary;
    private Integer replacementRiskLevel;
    private String replacementFundType;

    private Long errorId;
    private String errorNo;
    private Long settlementId;
    private String settlementNo;
    private Long orderId;
    private String orderNo;
    private Long orderDetailId;
    private Long taskId;
    private Long productId;
    private String productCode;
    private String productName;
    private Long accountId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private Long originalFundId;
    private String originalFundCode;
    private String originalFundName;
    private String originalFundType;
    private Integer originalFundRiskLevel;
    private String errorType;
    private String errorReason;
    private BigDecimal failedAmount;
    private BigDecimal failedShare;
    private String handleStatus;
    private String handleMethod;
    private Boolean replacementEligible;
    private Long replacementFundId;
    private String replacementFundCode;
    private String replacementFundName;
    private Long retryOrderId;
    private String retryOrderNo;
    private String retryOrderStatus;
    private Long handlerId;
    private String handlerName;
    private String handleOpinion;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private List<ErrorTradeCandidateResponse> candidates = new ArrayList<>();
    private List<ErrorTradeLogResponse> logs = new ArrayList<>();
    private List<DeliveryOrderResponse> retrySettlements = new ArrayList<>();
}
