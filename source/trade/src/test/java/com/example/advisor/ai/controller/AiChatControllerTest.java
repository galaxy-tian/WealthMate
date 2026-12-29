package com.example.advisor.ai.controller;

import com.example.advisor.ai.dto.AiChatResponse;
import com.example.advisor.ai.service.AiChatService;
import com.example.advisor.ai.service.AiConversationService;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.common.exception.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AiChatControllerTest {

    @Mock
    private AiChatService aiChatService;
    @Mock
    private AiConversationService aiConversationService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AiChatController(aiChatService, aiConversationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void chatReturnsSuccessResponse() throws Exception {
        when(aiChatService.chat(eq("Bearer fake-login-token"), any()))
                .thenReturn(new AiChatResponse("answer", "conv-001", "msg-001"));

        mockMvc.perform(post("/api/client/ai/chat")
                        .header("Authorization", "Bearer fake-login-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "query", "what is the model call chain?",
                                "conversationId", "conv-000"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.answer").value("answer"))
                .andExpect(jsonPath("$.data.conversationId").value("conv-001"))
                .andExpect(jsonPath("$.data.messageId").value("msg-001"));
    }

    @Test
    void blankQueryReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/client/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("query", "   "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        verifyNoInteractions(aiChatService);
    }

    @Test
    void invalidSceneReturnsJsonParsingError() throws Exception {
        mockMvc.perform(post("/api/client/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "query", "diagnose portfolio",
                                "scene", "UNKNOWN_SCENE"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        verifyNoInteractions(aiChatService);
    }

    @Test
    void unauthenticatedClientReturnsUnifiedError() throws Exception {
        when(aiChatService.chat(eq(null), any()))
                .thenThrow(new BusinessException(401, "login required"));

        mockMvc.perform(post("/api/client/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("query", "risk check"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("login required"));
    }
}
