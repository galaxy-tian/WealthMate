package com.example.advisor.client.dto;

import lombok.Data;

@Data
public class ClientAgreementSignRequest {
    private String version;

    private Long productId;
    private String tradeScene;
    private Boolean confirmed;
    private String clientRequestId;
}
