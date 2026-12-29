package com.example.advisor.ai.client;

import com.example.advisor.ai.config.DifyProperties;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

@Slf4j
@Component
public class DifyChatRestClient implements DifyChatClient {

    public static final String SAFE_ERROR_MESSAGE =
            "\u667a\u80fd\u6295\u987e\u670d\u52a1\u6682\u65f6\u4e0d\u53ef\u7528\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5";

    private final DifyProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public DifyChatRestClient(DifyProperties properties, RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this(properties, buildRestClient(properties, restClientBuilder), objectMapper);
    }

    DifyChatRestClient(DifyProperties properties, RestClient restClient, ObjectMapper objectMapper) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.restClient = Objects.requireNonNull(restClient, "restClient must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    private static RestClient buildRestClient(DifyProperties properties, RestClient.Builder restClientBuilder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Math.toIntExact(properties.getConnectTimeout().toMillis()));
        requestFactory.setReadTimeout(Math.toIntExact(properties.getReadTimeout().toMillis()));
        return restClientBuilder
                .baseUrl(normalizeBaseUrl(properties.getBaseUrl()))
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public DifyChatResponse chat(DifyChatRequest request) {
        CollectingStreamListener listener = new CollectingStreamListener();
        executeStreamingRequest(request, listener);
        DifyChatResponse response = listener.toResponse();
        validateCompleteResponse(response);
        return response;
    }

    @Override
    public void stream(DifyChatRequest request, DifyStreamListener listener) {
        executeStreamingRequest(request, Objects.requireNonNull(listener, "listener must not be null"));
    }

    private void executeStreamingRequest(DifyChatRequest request, DifyStreamListener listener) {
        if (!StringUtils.hasText(properties.getApiKey())) {
            log.warn("Dify API key is not configured");
            throw new DifyChatException(SAFE_ERROR_MESSAGE);
        }
        long startNanos = System.nanoTime();
        String scene = resolveScene(request);
        log.info("Dify streaming request started scene={}", scene);
        try {
            restClient.post()
                    .uri("/v1/chat-messages")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                    .body(request)
                    .exchange((httpRequest, httpResponse) -> {
                        HttpStatusCode statusCode = httpResponse.getStatusCode();
                        if (statusCode.isError()) {
                            log.warn("Dify API returned non-2xx status={}", statusCode.value());
                            throw new DifyChatException(SAFE_ERROR_MESSAGE);
                        }
                        try {
                            readStreamingResponse(httpResponse.getBody(), listener);
                            return null;
                        } catch (IOException ex) {
                            log.warn("Dify SSE read failed: type={}, reason={}",
                                    ex.getClass().getSimpleName(), rootCauseType(ex));
                            throw new DifyChatException(SAFE_ERROR_MESSAGE, ex);
                        }
                    });
            log.info("Dify SSE completed scene={} durationMs={}", scene, elapsedMillis(startNanos));
        } catch (DifyChatException ex) {
            log.warn("Dify SSE failed scene={} durationMs={} type={}",
                    scene, elapsedMillis(startNanos), ex.getClass().getSimpleName());
            throw ex;
        } catch (ResourceAccessException ex) {
            log.warn("Dify API access failed scene={} durationMs={} type={}, reason={}",
                    scene, elapsedMillis(startNanos), ex.getClass().getSimpleName(), rootCauseType(ex));
            throw new DifyChatException(SAFE_ERROR_MESSAGE, ex);
        } catch (RestClientException ex) {
            log.warn("Dify API request failed scene={} durationMs={} type={}",
                    scene, elapsedMillis(startNanos), ex.getClass().getSimpleName());
            throw new DifyChatException(SAFE_ERROR_MESSAGE, ex);
        }
    }

    DifyChatResponse readStreamingResponse(InputStream body) throws IOException {
        CollectingStreamListener listener = new CollectingStreamListener();
        readStreamingResponse(body, listener);
        return listener.toResponse();
    }

    void readStreamingResponse(InputStream body, DifyStreamListener listener) throws IOException {
        if (body == null) {
            log.warn("Dify SSE response body is empty");
            throw new DifyChatException(SAFE_ERROR_MESSAGE);
        }
        SseChatState state = new SseChatState();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
            String line;
            StringBuilder data = new StringBuilder();
            boolean hasData = false;
            while ((line = reader.readLine()) != null) {
                if (listener.isCancelled()) {
                    state.cancel();
                    break;
                }
                if (line.isEmpty()) {
                    if (hasData && processSseEvent(data.toString(), state, listener)) {
                        break;
                    }
                    data.setLength(0);
                    hasData = false;
                    continue;
                }
                if (line.startsWith(":")) {
                    continue;
                }
                if (line.startsWith("data:")) {
                    if (hasData) {
                        data.append('\n');
                    }
                    data.append(extractDataValue(line));
                    hasData = true;
                }
            }
            if (hasData && !state.isFinished() && !state.isCancelled()) {
                processSseEvent(data.toString(), state, listener);
            }
        }
        if (!state.isCancelled()) {
            state.toResponse();
        }
    }

    private boolean processSseEvent(String data, SseChatState state, DifyStreamListener listener) {
        String payload = data == null ? "" : data.trim();
        if (!StringUtils.hasText(payload)) {
            return false;
        }
        if ("[DONE]".equals(payload)) {
            state.finish();
            if (state.hasCompleteResponse()) {
                state.dispatchCompleted(listener);
            }
            return true;
        }

        JsonNode node;
        try {
            node = objectMapper.readTree(payload);
        } catch (JsonProcessingException ex) {
            log.warn("Dify SSE event parse failed: type={}", ex.getClass().getSimpleName());
            throw new DifyChatException(SAFE_ERROR_MESSAGE, ex);
        }

        String event = textValue(node, "event");
        if (event == null) {
            event = "";
        }
        state.captureIds(node);
        return switch (event) {
            case "message" -> {
                String answer = textValue(node, "answer");
                if (answer != null) {
                    state.appendAnswer(answer);
                    listener.onDelta(answer);
                }
                yield false;
            }
            case "message_replace" -> {
                String answer = textValue(node, "answer");
                if (answer != null) {
                    state.replaceAnswer(answer);
                    listener.onReplace(answer);
                }
                yield false;
            }
            case "message_end" -> {
                state.finish();
                state.dispatchCompleted(listener);
                yield true;
            }
            case "error" -> {
                log.warn("Dify SSE error event received code={}", safeCode(textValue(node, "code")));
                throw new DifyChatException(SAFE_ERROR_MESSAGE);
            }
            default -> false;
        };
    }

    private void validateCompleteResponse(DifyChatResponse response) {
        if (response == null) {
            log.warn("Dify SSE completed without response");
            throw new DifyChatException(SAFE_ERROR_MESSAGE);
        }
        if (!StringUtils.hasText(response.getAnswer())) {
            log.warn("Dify SSE completed with empty answer");
            throw new DifyChatException(SAFE_ERROR_MESSAGE);
        }
        if (!StringUtils.hasText(response.getConversationId())) {
            log.warn("Dify SSE completed without conversationId");
            throw new DifyChatException(SAFE_ERROR_MESSAGE);
        }
        if (!StringUtils.hasText(response.getMessageId())) {
            log.warn("Dify SSE completed without messageId");
            throw new DifyChatException(SAFE_ERROR_MESSAGE);
        }
    }

    private String extractDataValue(String line) {
        String value = line.substring("data:".length());
        return value.startsWith(" ") ? value.substring(1) : value;
    }

    private String textValue(JsonNode node, String fieldName) {
        JsonNode value = node.get(fieldName);
        return value == null || value.isNull() ? null : value.asText();
    }

    private String resolveScene(DifyChatRequest request) {
        if (request == null || request.getInputs() == null) {
            return "KNOWLEDGE_QA";
        }
        Object scene = request.getInputs().get("scene");
        return scene == null || !StringUtils.hasText(String.valueOf(scene)) ? "KNOWLEDGE_QA" : String.valueOf(scene);
    }

    private static String normalizeBaseUrl(String baseUrl) {
        String value = StringUtils.hasText(baseUrl) ? baseUrl.trim() : "http://localhost:8090";
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    private String rootCauseType(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getClass().getSimpleName();
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private String safeCode(String code) {
        if (!StringUtils.hasText(code)) {
            return "unknown";
        }
        String safe = code.replaceAll("[^A-Za-z0-9_.-]", "_");
        return safe.length() > 64 ? safe.substring(0, 64) : safe;
    }

    private final class SseChatState {

        private final StringBuilder answer = new StringBuilder();
        private String conversationId;
        private String messageId;
        private boolean finished;
        private boolean cancelled;
        private boolean completedDispatched;

        void appendAnswer(String value) {
            answer.append(value);
        }

        void replaceAnswer(String value) {
            answer.setLength(0);
            answer.append(value);
        }

        void captureIds(JsonNode node) {
            String eventConversationId = textValue(node, "conversation_id");
            if (StringUtils.hasText(eventConversationId)) {
                conversationId = eventConversationId;
            }
            String eventMessageId = textValue(node, "message_id");
            if (StringUtils.hasText(eventMessageId)) {
                messageId = eventMessageId;
            }
        }

        void finish() {
            finished = true;
        }

        boolean isFinished() {
            return finished;
        }

        void cancel() {
            cancelled = true;
        }

        boolean isCancelled() {
            return cancelled;
        }

        boolean hasCompleteResponse() {
            return answer.length() > 0 && StringUtils.hasText(conversationId) && StringUtils.hasText(messageId);
        }

        void dispatchCompleted(DifyStreamListener listener) {
            if (completedDispatched) {
                return;
            }
            completedDispatched = true;
            listener.onCompleted(conversationId, messageId);
        }

        DifyChatResponse toResponse() {
            if (!finished) {
                log.warn("Dify SSE ended without completion event");
                throw new DifyChatException(SAFE_ERROR_MESSAGE);
            }
            DifyChatResponse response = new DifyChatResponse();
            response.setAnswer(answer.toString());
            response.setConversationId(conversationId);
            response.setMessageId(messageId);
            validateCompleteResponse(response);
            return response;
        }
    }

    private final class CollectingStreamListener implements DifyStreamListener {

        private final StringBuilder answer = new StringBuilder();
        private String conversationId;
        private String messageId;

        @Override
        public void onDelta(String text) {
            answer.append(text);
        }

        @Override
        public void onReplace(String text) {
            answer.setLength(0);
            answer.append(text);
        }

        @Override
        public void onCompleted(String conversationId, String messageId) {
            this.conversationId = conversationId;
            this.messageId = messageId;
        }

        DifyChatResponse toResponse() {
            DifyChatResponse response = new DifyChatResponse();
            response.setAnswer(answer.toString());
            response.setConversationId(conversationId);
            response.setMessageId(messageId);
            validateCompleteResponse(response);
            return response;
        }
    }
}
