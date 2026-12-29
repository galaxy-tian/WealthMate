package com.example.advisor.trade.dto;

import com.example.advisor.trade.entity.FeeDetail;
import lombok.Data;

import java.util.List;

@Data
public class TradeOrderDetailResponse {
    private com.example.advisor.trade.service.impl.TradeCalendar.Status schedule;

    private Long orderId;
    private String orderNo;
    private String taskNo;
    private String rebalanceNo;
    private String rejectReason;
    private List<OrderErrorLink> errorLinks;
    private Long taskId;
    private Long productId;
    private Long wealthAccountId;
    private Long accountRebalanceId;
    private Long originalOrderId;
    private Long originalDeliveryId;
    private Long errorRecordId;
    private Long originalFundId;
    private Long replacementFundId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private String accountName;
    private String accountDisplayName;
    private String productName;
    private String orderType;
    private String sourceType;
    private String status;
    private List<TradeOrderItemResponse> items;
    private List<DeliveryOrderResponse> deliveries;
    private List<FeeDetail> fees;
}
