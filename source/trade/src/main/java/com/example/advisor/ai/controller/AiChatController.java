package com.example.advisor.ai.controller;

import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.AiChatResponse;
import com.example.advisor.ai.dto.AiConversationDetailResponse;
import com.example.advisor.ai.dto.AiConversationSummaryResponse;
import com.example.advisor.ai.service.AiChatService;
import com.example.advisor.ai.service.AiConversationService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
public class AiChatController {

    private final AiChatService aiChatService;
    private final AiConversationService aiConversationService;

    @PostMapping("/api/client/ai/chat")
    public ApiResponse<AiChatResponse> chat(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AiChatRequest request) {
        return ApiResponse.ok(aiChatService.chat(authorization, request));
    }

    @PostMapping(value = "/api/client/ai/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    public ResponseEntity<SseEmitter> stream(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AiChatRequest request) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
                .body(aiChatService.stream(authorization, request));
    }

    @GetMapping("/api/client/ai/conversations")
    public ApiResponse<PageResult<AiConversationSummaryResponse>> listConversations(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "pageNo", defaultValue = "1") int pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return ApiResponse.ok(aiConversationService.list(authorization, pageNo, pageSize));
    }

    @GetMapping("/api/client/ai/conversations/{conversationId}")
    public ApiResponse<AiConversationDetailResponse> conversationDetail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String conversationId) {
        return ApiResponse.ok(aiConversationService.detail(authorization, conversationId));
    }
}
