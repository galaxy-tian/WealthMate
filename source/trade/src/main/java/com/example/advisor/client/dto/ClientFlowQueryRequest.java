package com.example.advisor.client.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
public class ClientFlowQueryRequest extends ClientPageQuery {

    private String flowType;
    private Long productId;
    private Long orderId;
    private LocalDate startDate;
    private LocalDate endDate;
}
