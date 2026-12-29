package com.example.advisor.agreement.dto;

import lombok.Data;

@Data
public class AgreementSignRequest {

    private Long customerId;
    private Long productId;
    private Long templateId;
    private String remark;
}
