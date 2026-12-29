package com.example.advisor.client.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ClientIdentityVerificationResponse {

    private Long verificationId;
    private Long productId;
    private String tradeScene;
    private Boolean verified;
    private String verificationMethod;
    private LocalDateTime verifiedAt;
}
