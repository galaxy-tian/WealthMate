package com.example.advisor.client.dto;

import lombok.Data;

@Data
public class ClientIdentityVerificationRequest {

    private Long productId;
    private String tradeScene;
}
