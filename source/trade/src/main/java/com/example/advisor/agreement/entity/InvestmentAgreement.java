package com.example.advisor.agreement.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("investment_agreement")
public class InvestmentAgreement {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String agreementNo;
    private String signedVersion, signedTitle, signedContent;
    private Long customerId;
    private Long productId;
    private Long templateId;
    private String status;
    private LocalDateTime signedAt;
    private LocalDateTime revokedAt;
    private LocalDateTime terminatedAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
