package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("client_identity_verification")
public class ClientIdentityVerification {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private Long productId;
    private String verificationScene;
    private String verificationMethod;
    private String status;
    private LocalDateTime verifiedAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
