package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fund_style_profile")
public class FundStyleProfile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private LocalDate profileDate;
    private BigDecimal growthScore;
    private BigDecimal valueScore;
    private BigDecimal balancedScore;
    private BigDecimal defensiveScore;
    private BigDecimal aggressiveScore;
    private String primaryStyle;
    private String secondaryStyle;
    @com.baomidou.mybatisplus.annotation.TableField(exist=false)
    private BigDecimal comprehensiveScore;
    @com.baomidou.mybatisplus.annotation.TableField(exist=false)
    private Integer peerRanking;
    private LocalDateTime createTime;
}
