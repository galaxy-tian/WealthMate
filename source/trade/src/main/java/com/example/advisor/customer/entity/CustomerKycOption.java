package com.example.advisor.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("customer_kyc_option")
public class CustomerKycOption {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long questionId;
    private String optionCode;
    private String optionText;
    private BigDecimal score;
    private Integer sortNo;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
