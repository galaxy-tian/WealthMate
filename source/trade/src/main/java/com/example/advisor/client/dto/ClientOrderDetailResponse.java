package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientOrderDetailResponse {
    private boolean cancellable;
    private com.example.advisor.trade.service.impl.TradeFunding.Summary funding;
    private com.example.advisor.trade.service.impl.TradeCalendar.Status schedule;

    private OrderOverview overview = new OrderOverview();
    private ProductInfo product = new ProductInfo();
    private TradeOrderInfo tradeOrder = new TradeOrderInfo();
    private List<FundTradeItem> fundTrades = new ArrayList<>();
    private List<DeliveryResult> deliveries = new ArrayList<>();
    private List<FeeItem> fees = new ArrayList<>();
    private List<TimelineItem> timeline = new ArrayList<>();
    private String failureReason;
    private List<RelatedOrder> relatedErrorOrders = new ArrayList<>();

    @Data
    public static class OrderOverview {
        private Long orderId;
        private String orderNo;
        private String orderType;
        private String orderTypeLabel;
        private String productName;
        private BigDecimal applyAmount;
        private Long accountId;
        private BigDecimal referenceNav;
        private BigDecimal estimatedFee;
        private BigDecimal netProceeds;
        private BigDecimal applyShare;
        private BigDecimal confirmedAmount;
        private BigDecimal confirmedShare;
        private BigDecimal estimatedConfirmedAmount;
        private BigDecimal estimatedConfirmedShare;
        private BigDecimal actualConfirmedAmount;
        private BigDecimal actualConfirmedShare;
        private Boolean confirmationPending;
        private String confirmationNote;
        private BigDecimal feeAmount;
        private String status;
        private String statusLabel;
        private LocalDateTime applyTime;
        private LocalDateTime completedTime;
        private String failureReason;
    }

    @Data
    public static class ProductInfo {
        private Long productId;
        private String productCode;
        private String productName;
        private String riskLevel;
        private String riskLevelLabel;
        private String status;
        private String statusLabel;
    }

    @Data
    public static class TradeOrderInfo {
        private Long tradeOrderId;
        private String tradeOrderNo;
        private String tradeType;
        private String tradeTypeLabel;
        private BigDecimal totalAmount;
        private String status;
        private String statusLabel;
        private LocalDateTime createdTime;
        private LocalDateTime submittedTime;
    }

    @Data
    public static class FundTradeItem {
        private Long orderItemId;
        private Long fundId;
        private String fundCode;
        private String fundName;
        private String fundType;
        private String fundTypeLabel;
        private String direction;
        private String directionLabel;
        private BigDecimal applyAmount;
        private BigDecimal applyShare;
        private BigDecimal confirmedAmount;
        private BigDecimal confirmedShare;
        private LocalDate tradeDate;
        private BigDecimal referenceNav;
        private BigDecimal latestNav;
        private BigDecimal confirmedNav;
        private BigDecimal feeAmount;
        private String status;
        private String statusLabel;
        private String failureReason;
    }

    @Data
    public static class DeliveryResult {
        private Long settlementId;
        private String settlementNo;
        private Long orderItemId;
        private String fundName;
        private LocalDate confirmDate;
        private LocalDateTime settlementTime;
        private LocalDate tradeDate;
        private BigDecimal referenceNav;
        private BigDecimal latestNav;
        private BigDecimal confirmedNav;
        private BigDecimal confirmedAmount;
        private BigDecimal confirmedShare;
        private BigDecimal feeAmount;
        private String status;
        private String statusLabel;
        private String failureReason;
    }

    @Data
    public static class FeeItem {
        private Long feeId;
        private String feeNo;
        private String feeType;
        private String feeTypeLabel;
        private BigDecimal calculationBase;
        private BigDecimal feeRate;
        private BigDecimal feeAmount;
        private String status;
        private String statusLabel;
        private LocalDate chargeDate;
        private String description;
    }

    @Data
    public static class TimelineItem {
        private LocalDateTime time;
        private String title;
        private String description;
        private String status;
    }

    @Data
    public static class RelatedOrder {
        private Long orderId;
        private String orderNo;
        private String orderTypeLabel;
        private String statusLabel;
    }
}
