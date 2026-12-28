package com.example.advisor.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer")
public class Customer {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String customerNo;
    private String customerName;
    private String mobile;
    private String email;
    private String gender;
    private Integer age;
    private String region;
    private String riskLevel;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
