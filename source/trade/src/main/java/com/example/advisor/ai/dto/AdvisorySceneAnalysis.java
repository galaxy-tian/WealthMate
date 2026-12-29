package com.example.advisor.ai.dto;

import com.example.advisor.ai.enums.AiChatScene;

import java.time.OffsetDateTime;

public record AdvisorySceneAnalysis(
        AiChatScene scene,
        String contextVariable,
        String context,
        OffsetDateTime dataTime,
        Object payload
) {
}
