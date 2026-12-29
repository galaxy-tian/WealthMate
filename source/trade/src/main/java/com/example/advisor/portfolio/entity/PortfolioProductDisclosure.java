package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

@Data
@TableName("portfolio_product_disclosure")
public class PortfolioProductDisclosure {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private String disclosureNo;
    private String title;
    private String disclosureType;
    private String summary;
    private String content;
    private String fileUrl;
    private LocalDateTime publishTime;
    private LocalDate effectiveDate;
    private String creatorName;
    private String status;
    private String visibilityScope;
    private Integer importantFlag;
    private String riskLevel;
    private Integer isDeleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
