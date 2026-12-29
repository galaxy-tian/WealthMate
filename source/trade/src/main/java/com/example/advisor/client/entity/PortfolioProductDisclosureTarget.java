package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("portfolio_product_disclosure_target")
public class PortfolioProductDisclosureTarget {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long disclosureId;
    private Long customerId;
    private LocalDateTime createTime;
}
