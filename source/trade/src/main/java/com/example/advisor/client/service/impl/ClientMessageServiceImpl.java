package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientMessageResponse;
import com.example.advisor.client.dto.ClientMessageStatsResponse;
import com.example.advisor.client.entity.ClientMessage;
import com.example.advisor.client.mapper.ClientMessageMapper;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.client.service.ClientMessageService;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ClientMessageServiceImpl implements ClientMessageService {

    private final ClientIdentityResolver clientIdentityResolver;
    private final ClientMessageMapper messageMapper;

    @Override
    public List<ClientMessageResponse> list(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        return messageMapper.selectList(new LambdaQueryWrapper<ClientMessage>()
                        .eq(ClientMessage::getCustomerId, client.getCustomerId())
                        .orderByDesc(ClientMessage::getCreateTime)
                        .orderByDesc(ClientMessage::getId))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public ClientMessageStatsResponse stats(String authorization) {
        List<ClientMessageResponse> messages = list(authorization);
        return ClientMessageStatsResponse.builder()
                .unread(messages.stream().filter(ClientMessageResponse::getUnread).count())
                .risk(count(messages, "RISK"))
                .trade(count(messages, "TRADE"))
                .rebalance(count(messages, "REBALANCE"))
                .report(count(messages, "REPORT"))
                .build();
    }

    @Override
    public ClientMessageResponse detail(String authorization, Long messageId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        ClientMessage message = messageMapper.selectById(messageId);
        if (message == null || !Objects.equals(message.getCustomerId(), client.getCustomerId())) {
            throw new BusinessException(404, "消息不存在或无权查看");
        }
        return toResponse(message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(String authorization, Long messageId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        ClientMessage message = messageMapper.selectById(messageId);
        if (message == null || !Objects.equals(message.getCustomerId(), client.getCustomerId())) {
            throw new BusinessException(404, "消息不存在或无权查看");
        }
        message.setReadStatus("READ");
        messageMapper.updateById(message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAllRead(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        messageMapper.selectList(new LambdaQueryWrapper<ClientMessage>()
                        .eq(ClientMessage::getCustomerId, client.getCustomerId())
                        .eq(ClientMessage::getReadStatus, "UNREAD"))
                .forEach(message -> {
                    message.setReadStatus("READ");
                    messageMapper.updateById(message);
                });
    }

    private ClientMessageResponse toResponse(ClientMessage message) {
        ClientMessageResponse response = new ClientMessageResponse();
        response.setId(String.valueOf(message.getId()));
        response.setCategory(message.getCategory());
        response.setCategoryLabel(ClientLabelSupport.messageCategoryLabel(message.getCategory()));
        response.setTitle(message.getTitle());
        response.setSummary(message.getSummary());
        response.setContent(message.getContent());
        response.setCreatedAt(message.getCreateTime());
        response.setUnread(!"READ".equals(ClientLabelSupport.normalize(message.getReadStatus())));
        response.setPriority(message.getPriority());
        response.setPriorityLabel(ClientLabelSupport.priorityLabel(message.getPriority()));
        response.setRelatedType(message.getRelatedType());
        response.setRelatedId(message.getRelatedId());
        response.setActionText(message.getActionText());
        response.setActionPath(message.getActionPath());
        addDetail(response, "消息类型", response.getCategoryLabel());
        addDetail(response, "优先级", response.getPriorityLabel());
        if (message.getActionPath() != null) {
            addDetail(response, "跳转地址", message.getActionPath());
        }
        return response;
    }

    private long count(List<ClientMessageResponse> messages, String category) {
        return messages.stream()
                .filter(item -> category.equals(ClientLabelSupport.normalize(item.getCategory())))
                .count();
    }

    private void addDetail(ClientMessageResponse response, String label, String value) {
        ClientMessageResponse.MessageDetailRow row = new ClientMessageResponse.MessageDetailRow();
        row.setLabel(label);
        row.setValue(value == null ? "-" : value);
        response.getDetails().add(row);
    }
}
