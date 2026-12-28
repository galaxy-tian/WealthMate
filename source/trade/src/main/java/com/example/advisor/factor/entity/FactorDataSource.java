package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("factor_data_source")
public class FactorDataSource {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String sourceName;
    private String sourceType;
    private String configSummary;
    private String status;
    private LocalDateTime lastSyncTime;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
