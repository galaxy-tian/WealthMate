package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("rebalance_approval_log")
public class RebalanceApprovalLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String approvalNo;
    private String approvalRole;
    private String beforeStatus;
    private String afterStatus;
    private String approvalResult;
    private String approvalOpinion;
    private Long approverId;
    private String approverName;
    private LocalDateTime approvalTime;
    private LocalDateTime createTime;
}
