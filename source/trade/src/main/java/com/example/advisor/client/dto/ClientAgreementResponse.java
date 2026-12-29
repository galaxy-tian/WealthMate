package com.example.advisor.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ClientAgreementResponse {

    private Long agreementId;
    private Long templateId;
    private Long productId;
    private String templateCode;
    private String templateName;
    private String version;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String content;
    private String status;
    private Boolean signed;
    private LocalDateTime signedAt;
    private LocalDateTime updatedAt;
}
