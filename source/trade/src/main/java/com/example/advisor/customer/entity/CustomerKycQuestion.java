package com.example.advisor.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer_kyc_question")
public class CustomerKycQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String questionnaireCode;
    private String questionnaireTitle;
    private Integer questionnaireVersion;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Boolean testData;
    private String questionCode;
    private String questionText;
    private String questionType;
    private Integer sortNo;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
