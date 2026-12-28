package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("derived_factor")
public class DerivedFactor {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String factorCode;
    private String factorName;
    private String factorDesc;
    private String factorCategory;
    private String normalizationMethod;
    private String missingValueMethod;
    private String outlierMethod;
    private String calculationFrequency;
    private String status;
    private Integer version;
    private Long creatorId;
    private String creatorName;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
