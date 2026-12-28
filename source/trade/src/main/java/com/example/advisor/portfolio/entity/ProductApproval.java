package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("product_approval")
public class ProductApproval {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private Integer productVersion;
    private String auditNo;
    private String approvalType;
    private String status;
    private Long submitterId;
    private String submitterName;
    private Long approverId;
    private Long auditorId;
    private String auditorName;
    private String opinion;
    private String auditResult;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
