package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("fund_company")
public class FundCompany {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String companyCode;
    private String companyName;
    private String companyShortName;
    private LocalDateTime establishDate;
    private BigDecimal manageScale;
    private String description;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
