package com.example.advisor.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_conversation")
public class AiConversation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String conversationId;
    private Long customerId;
    private Long userId;
    private String title;
    private String scene;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
