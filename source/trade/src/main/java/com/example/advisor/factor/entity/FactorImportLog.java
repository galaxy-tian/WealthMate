package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("factor_import_log")
public class FactorImportLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String batchNo;
    private String factorCode;
    private String fileName;
    private String sourceType;
    private String importStatus;
    private Integer totalCount;
    private Integer successCount;
    private Integer failCount;
    private String errorMessage;
    private String operatorName;
    private Long createdBy;
    private LocalDateTime finishTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
