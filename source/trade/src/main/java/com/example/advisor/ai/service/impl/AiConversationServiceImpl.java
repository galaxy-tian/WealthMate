package com.example.advisor.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.ai.dto.AiConversationDetailResponse;
import com.example.advisor.ai.dto.AiConversationSummaryResponse;
import com.example.advisor.ai.dto.AiMessageResponse;
import com.example.advisor.ai.entity.AiConversation;
import com.example.advisor.ai.entity.AiMessage;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.mapper.AiConversationMapper;
import com.example.advisor.ai.mapper.AiMessageMapper;
import com.example.advisor.ai.service.AiConversationService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiConversationServiceImpl implements AiConversationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final ClientIdentityResolver clientIdentityResolver;
    private final AiConversationMapper conversationMapper;
    private final AiMessageMapper messageMapper;

    @Override
    public PageResult<AiConversationSummaryResponse> list(String authorization, int pageNo, int pageSize) {
        AuthenticatedClient client = requireClient(authorization);
        int safePageNo = Math.max(pageNo, 1);
        int safePageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        long offset = (long) (safePageNo - 1) * safePageSize;
        LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<AiConversation>()
                .eq(AiConversation::getCustomerId, client.getCustomerId())
                .eq(AiConversation::getStatus, "ACTIVE");
        Long total = conversationMapper.selectCount(wrapper);
        List<AiConversationSummaryResponse> records = conversationMapper.selectList(wrapper
                        .orderByDesc(AiConversation::getUpdateTime)
                        .orderByDesc(AiConversation::getId)
                        .last("LIMIT " + offset + "," + safePageSize))
                .stream()
                .map(this::toSummary)
                .toList();
        return PageResult.<AiConversationSummaryResponse>builder()
                .records(records)
                .total(total == null ? 0 : total)
                .pageNo(safePageNo)
                .pageSize(safePageSize)
                .build();
    }

    @Override
    public AiConversationDetailResponse detail(String authorization, String conversationId) {
        AuthenticatedClient client = requireClient(authorization);
        AiConversation conversation = requireConversation(client.getCustomerId(), conversationId);
        AiConversationDetailResponse response = new AiConversationDetailResponse();
        response.setConversationId(conversation.getConversationId());
        response.setTitle(conversation.getTitle());
        response.setScene(conversation.getScene());
        response.setUpdateTime(conversation.getUpdateTime());
        response.setMessages(messageMapper.selectList(new LambdaQueryWrapper<AiMessage>()
                        .eq(AiMessage::getCustomerId, client.getCustomerId())
                        .eq(AiMessage::getConversationId, conversationId)
                        .orderByAsc(AiMessage::getCreateTime)
                        .orderByAsc(AiMessage::getId))
                .stream()
                .map(this::toMessage)
                .toList());
        return response;
    }

    AiConversation resolveOrCreate(AuthenticatedClient client, String conversationId, AiChatScene scene, String titleSource) {
        if (StringUtils.hasText(conversationId)) {
            return requireConversation(client.getCustomerId(), conversationId.trim());
        }
        LocalDateTime now = LocalDateTime.now();
        AiConversation conversation = new AiConversation();
        conversation.setConversationId("ai-" + UUID.randomUUID().toString().replace("-", ""));
        conversation.setCustomerId(client.getCustomerId());
        conversation.setUserId(client.getUserId());
        conversation.setTitle(title(titleSource));
        conversation.setScene(scene.name());
        conversation.setStatus("ACTIVE");
        conversation.setCreateTime(now);
        conversation.setUpdateTime(now);
        conversationMapper.insert(conversation);
        return conversation;
    }

    AiMessage findAssistantByClientRequestId(Long customerId, String conversationId, String clientRequestId) {
        if (!StringUtils.hasText(clientRequestId)) {
            return null;
        }
        return messageMapper.selectOne(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getCustomerId, customerId)
                .eq(AiMessage::getConversationId, conversationId)
                .eq(AiMessage::getClientRequestId, clientRequestId.trim())
                .eq(AiMessage::getRole, "ASSISTANT")
                .last("LIMIT 1"));
    }

    boolean hasPendingUserRequest(Long customerId, String conversationId, String clientRequestId) {
        if (!StringUtils.hasText(clientRequestId)) {
            return false;
        }
        Long count = messageMapper.selectCount(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getCustomerId, customerId)
                .eq(AiMessage::getConversationId, conversationId)
                .eq(AiMessage::getClientRequestId, clientRequestId.trim())
                .eq(AiMessage::getRole, "USER"));
        return count != null && count > 0;
    }

    AiMessage saveUserMessage(AiConversation conversation, AiChatScene scene, String content, String clientRequestId) {
        return saveMessage(conversation, scene, "USER", content, clientRequestId, "OK");
    }

    AiMessage saveAssistantMessage(AiConversation conversation, AiChatScene scene, String content,
                                   String clientRequestId, String modelStatus, String externalMessageId) {
        AiMessage message = saveMessage(conversation, scene, "ASSISTANT", content, clientRequestId, modelStatus);
        if (StringUtils.hasText(externalMessageId)) {
            message.setMessageId(sanitizeMessageId(externalMessageId));
            messageMapper.updateById(message);
        }
        return message;
    }

    // Persist completed turns together. Do not hold a DB transaction open during a model request.
    @Transactional
    public AiMessage saveTurn(AuthenticatedClient client, String conversationId, AiChatScene scene, String question,
                              String answer, String requestId, String status) {
        AiConversation conversation = resolveOrCreate(client, conversationId, scene, question);
        AiMessage saved = findAssistantByClientRequestId(client.getCustomerId(), conversation.getConversationId(), requestId);
        if (saved != null) return saved;
        saveMessage(conversation, scene, "USER", question, requestId, status);
        return saveAssistantMessage(conversation, scene, answer, requestId, status, null);
    }

    public void checkOwnership(AuthenticatedClient client, String conversationId) {
        if (StringUtils.hasText(conversationId)) requireConversation(client.getCustomerId(), conversationId);
    }

    List<AiMessage> recentMessages(Long customerId, String conversationId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 12));
        List<AiMessage> descending = messageMapper.selectList(new LambdaQueryWrapper<AiMessage>()
                .ne(AiMessage::getModelStatus, "LOCAL_ARCHIVE")
                .eq(AiMessage::getCustomerId, customerId)
                .eq(AiMessage::getConversationId, conversationId)
                .orderByDesc(AiMessage::getCreateTime)
                .orderByDesc(AiMessage::getId)
                .last("LIMIT " + safeLimit));
        List<AiMessage> ascending = new ArrayList<>(descending);
        Collections.reverse(ascending);
        return ascending;
    }

    private AiMessage saveMessage(AiConversation conversation, AiChatScene scene, String role, String content,
                                  String clientRequestId, String modelStatus) {
        LocalDateTime now = LocalDateTime.now();
        AiMessage message = new AiMessage();
        message.setMessageId("aimsg-" + UUID.randomUUID().toString().replace("-", ""));
        message.setConversationId(conversation.getConversationId());
        message.setCustomerId(conversation.getCustomerId());
        message.setRole(role);
        message.setScene(scene.name());
        message.setContent(content == null ? "" : content);
        message.setClientRequestId(StringUtils.hasText(clientRequestId) ? clientRequestId.trim() : null);
        message.setModelStatus(StringUtils.hasText(modelStatus) ? modelStatus : "OK");
        message.setCreateTime(now);
        messageMapper.insert(message);

        conversation.setUpdateTime(now);
        conversationMapper.updateById(conversation);
        return message;
    }

    private AiConversation requireConversation(Long customerId, String conversationId) {
        if (!StringUtils.hasText(conversationId)) {
            throw new BusinessException(404, "AI 会话不存在");
        }
        AiConversation conversation = conversationMapper.selectOne(new LambdaQueryWrapper<AiConversation>()
                .eq(AiConversation::getCustomerId, customerId)
                .eq(AiConversation::getConversationId, conversationId.trim())
                .eq(AiConversation::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (conversation == null) {
            throw new BusinessException(404, "AI 会话不存在");
        }
        return conversation;
    }

    private AuthenticatedClient requireClient(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (client.getCustomerId() == null || client.getUserId() == null) {
            throw new BusinessException(403, "当前账号未绑定客户身份");
        }
        return client;
    }

    private AiConversationSummaryResponse toSummary(AiConversation conversation) {
        AiConversationSummaryResponse response = new AiConversationSummaryResponse();
        response.setConversationId(conversation.getConversationId());
        response.setTitle(conversation.getTitle());
        response.setScene(conversation.getScene());
        response.setUpdateTime(conversation.getUpdateTime());
        AiMessage lastMessage = messageMapper.selectOne(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getCustomerId, conversation.getCustomerId())
                .eq(AiMessage::getConversationId, conversation.getConversationId())
                .orderByDesc(AiMessage::getCreateTime)
                .orderByDesc(AiMessage::getId)
                .last("LIMIT 1"));
        response.setLastMessageSummary(lastMessage == null ? "" : summary(lastMessage.getContent(), 48));
        return response;
    }

    private AiMessageResponse toMessage(AiMessage message) {
        AiMessageResponse response = new AiMessageResponse();
        response.setMessageId(message.getMessageId());
        response.setRole(message.getRole());
        response.setScene(message.getScene());
        response.setContent(message.getContent());
        response.setModelStatus(message.getModelStatus());
        response.setCreateTime(message.getCreateTime());
        return response;
    }

    private String title(String value) {
        String text = summary(value, 28);
        return StringUtils.hasText(text) ? text : "新的 AI 会话";
    }

    private String summary(String value, int max) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String normalized = value.replace('\n', ' ').replace('\r', ' ').trim();
        return normalized.length() <= max ? normalized : normalized.substring(0, max) + "...";
    }

    private String sanitizeMessageId(String value) {
        String safe = value.replaceAll("[^A-Za-z0-9_.:-]", "_");
        return safe.length() > 80 ? safe.substring(0, 80) : safe;
    }
}
