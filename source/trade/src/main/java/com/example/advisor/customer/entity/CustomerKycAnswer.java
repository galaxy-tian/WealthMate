package com.example.advisor.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer_kyc_answer")
public class CustomerKycAnswer {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private Long questionId;
    private Long optionId;
    private String answerText;
    private String batchNo;
    private LocalDateTime answeredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
