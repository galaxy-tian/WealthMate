package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientMessageResponse;
import com.example.advisor.client.dto.ClientMessageStatsResponse;

import java.util.List;

public interface ClientMessageService {

    List<ClientMessageResponse> list(String authorization);

    ClientMessageStatsResponse stats(String authorization);

    ClientMessageResponse detail(String authorization, Long messageId);

    void markRead(String authorization, Long messageId);

    void markAllRead(String authorization);
}
