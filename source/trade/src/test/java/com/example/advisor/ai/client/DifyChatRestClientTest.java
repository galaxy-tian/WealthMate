package com.example.advisor.ai.client;

import com.example.advisor.ai.config.DifyProperties;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(OutputCaptureExtension.class)
class DifyChatRestClientTest {

    private static final String API_KEY = "test-secret-key";
    private static final String BASE_URL = "http://dify.test";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void multipleMessageEventsAreConcatenatedAndChineseTextIsDecoded() throws Exception {
        DifyChatResponse response = parserClient().readStreamingResponse(stream(
                sse(json("message", "hello ", "conv-1", "msg-1")) +
                        sse(json("message", "\u4e2d\u6587", "conv-1", "msg-1")) +
                        sse(json("message_end", null, "conv-1", "msg-1"))));

        assertEquals("hello \u4e2d\u6587", response.getAnswer());
        assertEquals("conv-1", response.getConversationId());
        assertEquals("msg-1", response.getMessageId());
    }

    @Test
    void splitNetworkChunksAreParsedAcrossReadBoundaries() throws Exception {
        String sse = sse(json("message", "\u5206\u5757", "conv-2", "msg-2")) +
                sse(json("message_end", null, "conv-2", "msg-2"));

        DifyChatResponse response = parserClient().readStreamingResponse(new ChunkedInputStream(sse, 3));

        assertEquals("\u5206\u5757", response.getAnswer());
        assertEquals("conv-2", response.getConversationId());
        assertEquals("msg-2", response.getMessageId());
    }

    @Test
    void multipleDataLinesAreMergedBeforeJsonParsing() throws Exception {
        String sse = """
                data: {
                data: "event":"message",
                data: "answer":"multi-line",
                data: "conversation_id":"conv-3",
                data: "message_id":"msg-3"
                data: }

                """ + sse(json("message_end", null, "conv-3", "msg-3"));

        DifyChatResponse response = parserClient().readStreamingResponse(stream(sse));

        assertEquals("multi-line", response.getAnswer());
        assertEquals("conv-3", response.getConversationId());
        assertEquals("msg-3", response.getMessageId());
    }

    @Test
    void heartbeatsCommentsBlankLinesAndUnknownEventsAreIgnored() throws Exception {
        String sse = ": ping\n\n" +
                "\n" +
                sse("{\"task_id\":\"task-1\"}") +
                sse("{\"event\":\"workflow_started\"}") +
                sse(json("message", "answer", "conv-4", "msg-4")) +
                sse(json("message_end", null, "conv-4", "msg-4"));

        DifyChatResponse response = parserClient().readStreamingResponse(stream(sse));

        assertEquals("answer", response.getAnswer());
        assertEquals("conv-4", response.getConversationId());
        assertEquals("msg-4", response.getMessageId());
    }

    @Test
    void messageReplaceOverridesAccumulatedAnswer() throws Exception {
        String sse = sse(json("message", "old", "conv-5", "msg-5")) +
                sse(json("message_replace", "new answer", "conv-5", "msg-5")) +
                sse(json("message_end", null, "conv-5", "msg-5"));

        DifyChatResponse response = parserClient().readStreamingResponse(stream(sse));

        assertEquals("new answer", response.getAnswer());
        assertEquals("conv-5", response.getConversationId());
        assertEquals("msg-5", response.getMessageId());
    }

    @Test
    void messageEndCompletesImmediately() throws Exception {
        String sse = sse(json("message", "done", "conv-6", "msg-6")) +
                sse(json("message_end", null, "conv-6", "msg-6")) +
                sse("{\"event\":\"error\",\"code\":\"should_not_be_read\"}");

        DifyChatResponse response = parserClient().readStreamingResponse(stream(sse));

        assertEquals("done", response.getAnswer());
        assertEquals("conv-6", response.getConversationId());
        assertEquals("msg-6", response.getMessageId());
    }

    @Test
    void doneMarkerCompletesStreamWhenResponseIsAlreadyComplete() throws Exception {
        String sse = sse(json("message", "done marker", "conv-7", "msg-7")) +
                "data: [DONE]\n\n";

        DifyChatResponse response = parserClient().readStreamingResponse(stream(sse));

        assertEquals("done marker", response.getAnswer());
        assertEquals("conv-7", response.getConversationId());
        assertEquals("msg-7", response.getMessageId());
    }

    @Test
    void errorEventBecomesSafeExceptionAndDoesNotLeakSecrets(CapturedOutput output) {
        DifyChatException ex = assertThrows(DifyChatException.class, () -> parserClient().readStreamingResponse(stream(
                sse("{\"event\":\"error\",\"code\":\"invalid-secret\",\"message\":\"" + API_KEY + "\"}"))));

        assertEquals(DifyChatRestClient.SAFE_ERROR_MESSAGE, ex.getMessage());
        assertDoesNotLeakSecrets(output);
    }

    @Test
    void eofWithoutCompletionEventFails() throws Exception {
        DifyChatException ex = assertThrows(DifyChatException.class, () -> parserClient().readStreamingResponse(stream(
                sse(json("message", "partial", "conv-8", "msg-8")))));

        assertEquals(DifyChatRestClient.SAFE_ERROR_MESSAGE, ex.getMessage());
    }

    @Test
    void emptyAnswerFails() throws Exception {
        String sse = sse(json("message", "", "conv-9", "msg-9")) +
                sse(json("message_end", null, "conv-9", "msg-9"));

        DifyChatException ex = assertThrows(DifyChatException.class,
                () -> parserClient().readStreamingResponse(stream(sse)));

        assertEquals(DifyChatRestClient.SAFE_ERROR_MESSAGE, ex.getMessage());
    }

    @Test
    void non2xxStatusFailsWithoutLeakingSecrets(CapturedOutput output) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        DifyChatRestClient client = new DifyChatRestClient(properties(), builder.build(), objectMapper);

        server.expect(requestTo(BASE_URL + "/v1/chat-messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + API_KEY))
                .andExpect(content().string(containsString("\"response_mode\":\"streaming\"")))
                .andExpect(content().string(containsString("\"auto_generate_name\":false")))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"" + API_KEY + "\"}"));

        DifyChatException ex = assertThrows(DifyChatException.class, () -> client.chat(request("hello")));

        server.verify();
        assertEquals(DifyChatRestClient.SAFE_ERROR_MESSAGE, ex.getMessage());
        assertDoesNotLeakSecrets(output);
    }

    @Test
    void chatSendsStreamingRequestAndConsumesSse() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        DifyChatRestClient client = new DifyChatRestClient(properties(), builder.build(), objectMapper);

        server.expect(requestTo(BASE_URL + "/v1/chat-messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + API_KEY))
                .andExpect(content().string(containsString("\"query\":\"hello\"")))
                .andExpect(content().string(containsString("\"response_mode\":\"streaming\"")))
                .andExpect(content().string(containsString("\"conversation_id\":\"\"")))
                .andExpect(content().string(containsString("\"user\":\"client-7\"")))
                .andExpect(content().string(containsString("\"auto_generate_name\":false")))
                .andRespond(withSuccess(
                        sse(json("message", "ok", "conv-http", "msg-http")) +
                                sse(json("message_end", null, "conv-http", "msg-http")),
                        MediaType.TEXT_EVENT_STREAM));

        DifyChatResponse response = client.chat(request("hello"));

        server.verify();
        assertEquals("ok", response.getAnswer());
        assertEquals("conv-http", response.getConversationId());
        assertEquals("msg-http", response.getMessageId());
    }

    @Test
    void streamSendsAutoGenerateNameFalseWithExistingConversationAndNoRenameRequest(CapturedOutput output) throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        DifyChatRestClient client = new DifyChatRestClient(properties(), builder.build(), objectMapper);
        List<String> events = new ArrayList<>();

        server.expect(requestTo(BASE_URL + "/v1/chat-messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + API_KEY))
                .andExpect(content().string(containsString("\"query\":\"sensitive user question\"")))
                .andExpect(content().string(containsString("\"response_mode\":\"streaming\"")))
                .andExpect(content().string(containsString("\"conversation_id\":\"conv-existing\"")))
                .andExpect(content().string(containsString("\"auto_generate_name\":false")))
                .andRespond(withSuccess(
                        sse(json("message", "ok", "conv-existing", "msg-stream-http")) +
                                sse(json("message_end", null, "conv-existing", "msg-stream-http")),
                        MediaType.TEXT_EVENT_STREAM));

        client.stream(request("sensitive user question", "conv-existing"), new DifyStreamListener() {
            @Override
            public void onDelta(String text) {
                events.add("delta:" + text);
            }

            @Override
            public void onReplace(String text) {
                events.add("replace:" + text);
            }

            @Override
            public void onCompleted(String conversationId, String messageId) {
                events.add("completed:" + conversationId + ":" + messageId);
            }
        });

        server.verify();
        assertEquals(List.of("delta:ok", "completed:conv-existing:msg-stream-http"), events);
        assertDoesNotLeakSecrets(output);
        String logs = output.getOut() + output.getErr();
        assertFalse(logs.contains("sensitive user question"));
        assertFalse(logs.contains("conv-existing"));
    }

    @Test
    void streamingListenerReceivesDeltaReplaceAndCompletedCallbacks() throws Exception {
        List<String> events = new ArrayList<>();
        DifyStreamListener listener = new DifyStreamListener() {
            @Override
            public void onDelta(String text) {
                events.add("delta:" + text);
            }

            @Override
            public void onReplace(String text) {
                events.add("replace:" + text);
            }

            @Override
            public void onCompleted(String conversationId, String messageId) {
                events.add("completed:" + conversationId + ":" + messageId);
            }
        };

        parserClient().readStreamingResponse(stream(
                sse(json("message", "a", "conv-stream", "msg-stream")) +
                        sse(json("message", "b", "conv-stream", "msg-stream")) +
                        sse(json("message_replace", "final", "conv-stream", "msg-stream")) +
                        sse(json("message_end", null, "conv-stream", "msg-stream"))),
                listener);

        assertEquals(List.of(
                "delta:a",
                "delta:b",
                "replace:final",
                "completed:conv-stream:msg-stream"), events);
    }

    @Test
    void cancelledStreamingListenerStopsDispatchingFurtherEvents() throws Exception {
        List<String> events = new ArrayList<>();
        AtomicBoolean cancelled = new AtomicBoolean(false);
        DifyStreamListener listener = new DifyStreamListener() {
            @Override
            public void onDelta(String text) {
                events.add("delta:" + text);
                cancelled.set(true);
            }

            @Override
            public void onReplace(String text) {
                events.add("replace:" + text);
            }

            @Override
            public void onCompleted(String conversationId, String messageId) {
                events.add("completed:" + conversationId + ":" + messageId);
            }

            @Override
            public boolean isCancelled() {
                return cancelled.get();
            }
        };

        parserClient().readStreamingResponse(stream(
                sse(json("message", "first", "conv-cancel", "msg-cancel")) +
                        sse(json("message", "second", "conv-cancel", "msg-cancel")) +
                        sse(json("message_end", null, "conv-cancel", "msg-cancel"))),
                listener);

        assertEquals(List.of("delta:first"), events);
    }

    private DifyChatRestClient parserClient() {
        return new DifyChatRestClient(properties(), RestClient.builder().baseUrl(BASE_URL).build(), objectMapper);
    }

    private DifyProperties properties() {
        DifyProperties properties = new DifyProperties();
        properties.setBaseUrl(BASE_URL);
        properties.setApiKey(API_KEY);
        return properties;
    }

    private DifyChatRequest request(String query) {
        return request(query, "");
    }

    private DifyChatRequest request(String query, String conversationId) {
        return DifyChatRequest.builder()
                .inputs(Map.of())
                .query(query)
                .responseMode("streaming")
                .conversationId(conversationId)
                .user("client-7")
                .build();
    }

    private String json(String event, String answer, String conversationId, String messageId) throws IOException {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("event", event);
        if (answer != null) {
            payload.put("answer", answer);
        }
        payload.put("conversation_id", conversationId);
        payload.put("message_id", messageId);
        return objectMapper.writeValueAsString(payload);
    }

    private String sse(String json) {
        return "data: " + json + "\n\n";
    }

    private InputStream stream(String value) {
        return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
    }

    private void assertDoesNotLeakSecrets(CapturedOutput output) {
        String logs = output.getOut() + output.getErr();
        assertFalse(logs.contains(API_KEY));
        assertFalse(logs.contains("Bearer"));
        assertFalse(logs.contains("Authorization"));
    }

    private static final class ChunkedInputStream extends InputStream {

        private final byte[] bytes;
        private final int chunkSize;
        private int index;

        private ChunkedInputStream(String value, int chunkSize) {
            this.bytes = value.getBytes(StandardCharsets.UTF_8);
            this.chunkSize = chunkSize;
        }

        @Override
        public int read() {
            if (index >= bytes.length) {
                return -1;
            }
            return bytes[index++] & 0xff;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            if (index >= bytes.length) {
                return -1;
            }
            int count = Math.min(Math.min(length, chunkSize), bytes.length - index);
            System.arraycopy(bytes, index, buffer, offset, count);
            index += count;
            return count;
        }
    }
}
