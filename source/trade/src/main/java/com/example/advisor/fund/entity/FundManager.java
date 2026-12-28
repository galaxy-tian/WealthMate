package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fund_manager")
public class FundManager {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String managerCode;
    private String managerName;
    private String education;
    private String profile;
    private LocalDateTime qualificationDate;
    private String introduction;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
