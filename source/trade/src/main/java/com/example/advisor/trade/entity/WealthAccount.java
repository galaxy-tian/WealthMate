package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("wealth_account")
public class WealthAccount {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private Long productId;
    private String status;
    private Boolean isTestData;
    private BigDecimal availableCash;
    private BigDecimal frozenAmount;
    private BigDecimal totalAsset;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
