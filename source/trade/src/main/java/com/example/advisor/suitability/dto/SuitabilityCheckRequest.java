package com.example.advisor.suitability.dto;

import lombok.Data;

@Data
public class SuitabilityCheckRequest {

    private Long customerId;
    private Long productId;
    private Boolean customerConfirmed;
}
