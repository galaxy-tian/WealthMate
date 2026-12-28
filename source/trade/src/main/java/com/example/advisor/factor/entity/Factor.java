package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("factor")
public class Factor {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String factorCode;
    private String factorName;
    private String factorType;
    private String factorCategory;
    private String targetType;
    private String sourceType;
    private String dataSource;
    private String valueUnit;
    private String calculationFrequency;
    private String formula;
    private String description;
    private String applicableScope;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
