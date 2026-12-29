package com.example.advisor.trade.dto;

import lombok.Data;

@Data
public class OrderErrorLink {
    private Long errorId;
    private String errorNo;
    private String handleStatus;
    private Long orderItemId;
    private Long originalOrderId;
    private String originalOrderNo;
    private Long retryOrderId;
    private String retryOrderNo;
}
