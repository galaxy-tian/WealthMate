package com.example.advisor.ai.controller;

import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.impl.AiConversationServiceImpl;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Browser-side rule explanations are personal notes, never server/model context. */
@RestController
@RequiredArgsConstructor
public class AiLocalTurnController {
    private final ClientIdentityResolver identity;
    private final AiConversationServiceImpl conversations;
    public record LocalTurn(AiChatScene scene, String query, String answer) {}

    @PostMapping("/api/client/ai/local-turns")
    public ApiResponse<Map<String,String>> archive(@RequestHeader("Authorization") String auth,
                                                 @RequestBody LocalTurn request) {
        var client = identity.requireClient(auth);
        if (request.scene() == null || request.query() == null || request.query().isBlank() ||
            request.answer() == null || request.answer().isBlank() ||
            request.query().length()>1200 || request.answer().length()>10000) {
            throw new BusinessException(400, "本地问答记录为空或内容过长");
        }
        var turn = conversations.saveTurn(client, null, request.scene(), request.query().strip(),
                request.answer().strip(), UUID.randomUUID().toString(), "LOCAL_ARCHIVE");
        return ApiResponse.ok(Map.of("conversationId", turn.getConversationId(), "messageId", turn.getMessageId()));
    }
}
