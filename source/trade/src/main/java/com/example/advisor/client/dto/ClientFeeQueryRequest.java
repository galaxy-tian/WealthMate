package com.example.advisor.client.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
public class ClientFeeQueryRequest extends ClientPageQuery {

    private String feeType;
    private Long productId;
    private Long orderId;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
}
