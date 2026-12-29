package com.example.advisor.client.dto;

import lombok.Data;

@Data
public class ClientSuitabilityCheckRequest {

    private Long productId;
    private String tradeScene;
    private Boolean customerConfirmed;
}
