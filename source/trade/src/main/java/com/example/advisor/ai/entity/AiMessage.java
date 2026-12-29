package com.example.advisor.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_message")
public class AiMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String messageId;
    private String conversationId;
    private Long customerId;
    private String role;
    private String scene;
    private String content;
    private String clientRequestId;
    private String modelStatus;
    private LocalDateTime createTime;
}
