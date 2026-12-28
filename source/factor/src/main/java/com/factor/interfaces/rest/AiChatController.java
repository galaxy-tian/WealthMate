package com.factor.interfaces.rest;

import com.factor.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * 智能聊天助手代理：优先调用本地 Ollama 大模型（离线可用），
 * Ollama 不可用时回退 Dify；两者都不可用则返回失败，由前端内置引擎兜底。
 * 前端 → 后端 → 本地大模型 / Dify Service API
 */
@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    @Value("${dify.api-url:http://localhost/v1}")
    private String difyBaseUrl;

    @Value("${dify.api-key:app-xxxxx}")
    private String difyApiKey;

    // ── 本地 Ollama 大模型配置 ──
    @Value("${ollama.base-url:http://127.0.0.1:11434}")
    private String ollamaBaseUrl;

    @Value("${ollama.model:qwen2.5:7b}")
    private String ollamaModel;

    @Value("${ollama.enabled:true}")
    private boolean ollamaEnabled;

    @Value("${ollama.system-prompt:你是富伴WealthMate的基金与因子研究助手。请用简体中文简洁回答基金、因子、多因子模型相关问题；不确定的内容如实说明，不要编造数据。}")
    private String ollamaSystemPrompt;

    @org.springframework.beans.factory.annotation.Autowired
    private jakarta.servlet.http.HttpServletRequest http;

    private String actorId() {
        Object id = http.getAttribute("actorId");
        if (id == null) throw new BusinessException("请先登录");
        return String.valueOf(id);
    }

    private String difyUser() {
        if (difyApiKey == null || difyApiKey.isBlank() || "app-xxxxx".equals(difyApiKey))
            throw new BusinessException("尚未配置智能助手");
        return "wealthmate-factor-" + actorId();
    }

    /** 本地 Ollama 是否可用：探活 /api/tags，5 秒内返回才算就绪。 */
    private boolean ollamaReady() {
        if (!ollamaEnabled) return false;
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(2000);
            factory.setReadTimeout(3000);
            RestTemplate probe = new RestTemplate(factory);
            probe.getForObject(ollamaBaseUrl + "/api/tags", Map.class);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private final RestTemplate rest = new RestTemplate();

    /** 发送聊天消息：本地大模型优先，阻塞模式一次返回，结构对齐前端 res.data.answer */
    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody Map<String, Object> body) {
        actorId(); // 未登录直接抛错
        String query = Objects.toString(body.getOrDefault("query", ""), "").trim();
        if (query.isBlank()) {
            return ResponseEntity.ok(Map.of("success", false, "error", "请输入问题"));
        }

        // 1) 本地 Ollama 大模型（离线可用，优先）
        if (ollamaReady()) {
            try {
                String answer = ollamaChat(query);
                if (answer != null && !answer.isBlank()) {
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("answer", answer);
                    data.put("conversation_id", "");
                    data.put("source", "ollama");
                    return ResponseEntity.ok(Map.of("success", true, "data", data));
                }
            } catch (Exception ignored) {
                // 本地模型异常时继续尝试 Dify
            }
        }

        // 2) 回退 Dify（需配置 API Key）
        try {
            ResponseEntity<Map> resp = rest.postForEntity(difyBaseUrl + "/chat-messages",
                    difyEntity(query, body), Map.class);
            return ResponseEntity.ok(Map.of("success", true, "data", resp.getBody()));
        } catch (Exception e) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("success", false);
            err.put("error", "本地大模型与 Dify 均不可用：" + e.getMessage());
            return ResponseEntity.status(500).body(err);
        }
    }

    /** 调用 Ollama /api/chat（OpenAI 兼容之外的原生接口），返回模型回复文本。 */
    private String ollamaChat(String query) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("model", ollamaModel);
        req.put("stream", false);
        req.put("messages", List.of(
                Map.of("role", "system", "content", ollamaSystemPrompt),
                Map.of("role", "user", "content", query)
        ));
        req.put("options", Map.of("temperature", 0.3, "num_predict", 1024));

        // 本地推理可能较慢，单独放宽超时到 120 秒。
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(120000);
        RestTemplate client = new RestTemplate(factory);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> resp = client.postForObject(ollamaBaseUrl + "/api/chat",
                new HttpEntity<>(req, headers), Map.class);
        if (resp == null) return null;
        Object message = resp.get("message");
        if (message instanceof Map<?, ?> m) {
            Object content = m.get("content");
            return content == null ? null : String.valueOf(content);
        }
        return Objects.toString(resp.get("response"), null);
    }

    private HttpEntity<Map<String, Object>> difyEntity(String query, Map<String, Object> body) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("query", query);
        req.put("inputs", body.getOrDefault("inputs", Map.of()));
        req.put("response_mode", "blocking");
        req.put("user", difyUser());
        req.put("conversation_id", body.getOrDefault("conversation_id", ""));
        req.put("auto_generate_name", false);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(difyApiKey);
        return new HttpEntity<>(req, headers);
    }

    @GetMapping("/conversations/{id}/messages")
    public ResponseEntity<Map<String, Object>> history(@PathVariable String id) {
        if (!id.matches("[0-9a-zA-Z_-]{1,100}")) throw new BusinessException("会话编号无效");
        String url = difyBaseUrl + "/messages?conversation_id=" + id + "&limit=100&user=" + difyUser();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(difyApiKey);
        var response = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        return ResponseEntity.ok(Map.of("success", true, "data", response.getBody()));
    }

    /** 获取会话列表（本地大模型无会话持久化，返回空列表避免前端报错） */
    @GetMapping("/conversations")
    public ResponseEntity<Map<String, Object>> conversations(@RequestParam(defaultValue = "20") int limit) {
        actorId();
        return ResponseEntity.ok(Map.of("success", true, "data", Map.of("data", List.of())));
    }

    /** 删除会话（本地大模型无会话持久化，直接返回成功） */
    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Map<String, Object>> deleteConversation(@PathVariable String id) {
        actorId();
        return ResponseEntity.ok(Map.of("success", true));
    }
}