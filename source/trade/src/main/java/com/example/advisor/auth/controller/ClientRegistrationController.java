package com.example.advisor.auth.controller;

import com.example.advisor.auth.service.impl.ClientRegistrationService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@RestController
@ConditionalOnProperty(name = "advisor.unified", havingValue = "true")
public class ClientRegistrationController {
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]{3,31}");
    private static final Pattern REAL_NAME = Pattern.compile("[\\p{IsHan}A-Za-z][\\p{IsHan}A-Za-z ·-]{0,31}");
    private static final Pattern PASSWORD = Pattern.compile("(?=.*[a-zA-Z])(?=.*[0-9])[^\\p{Z}\\p{C}]{8,32}");
    private final ClientRegistrationService clients;

    public ClientRegistrationController(ClientRegistrationService clients) {
        this.clients = clients;
    }

    @PostMapping(value = "/api/auth/register", consumes = "application/json")
    public ApiResponse<Void> register(@RequestBody JsonNode fields) {
        // Only accept the three public form fields. Never bind a role or customer identifier.
        if (!fields.isObject() || fields.size() != 3 || !fields.path("username").isTextual()
                || !fields.path("password").isTextual() || !fields.path("realName").isTextual()) {
            throw new BusinessException(400, "注册仅需填写用户名、姓名和密码");
        }
        String username = fields.get("username").textValue().strip();
        String realName = fields.get("realName").textValue().strip();
        String password = fields.get("password").textValue();
        if (!USERNAME.matcher(username).matches()) {
            throw new BusinessException(400, "用户名需以字母开头，包含 4 至 32 位字母、数字或下划线");
        }
        if (!REAL_NAME.matcher(realName).matches()) {
            throw new BusinessException(400, "姓名需以汉字或字母开头，可含空格、间隔号和连字符，最多 32 字");
        }
        if (password.length() > 64 || !PASSWORD.matcher(password).matches()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(400, "密码需为 8 至 32 位，包含字母和数字，不含空白，最多 72 字节");
        }
        clients.register(username, password, realName);
        return ApiResponse.ok(null);
    }
}
