package com.example.advisor.auth.controller;

import com.example.advisor.auth.service.impl.PersonalAccountService;
import com.example.advisor.common.api.ApiResponse;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me")
@ConditionalOnProperty(name = "advisor.unified", havingValue = "true")
@RequiredArgsConstructor
public class PersonalAccountController {
    private final PersonalAccountService accounts;

    @GetMapping
    public ApiResponse<Map<String,Object>> me(
            @RequestHeader(value = "Authorization", required = false) String token) {
        return ApiResponse.ok(accounts.profile(token));
    }

    @PatchMapping(consumes = "application/json")
    public ApiResponse<Map<String,Object>> edit(
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody JsonNode changes) {
        return ApiResponse.ok(accounts.update(token, changes));
    }

    @PostMapping(value = "/password", consumes = "application/json")
    public ApiResponse<Void> password(
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody JsonNode input) {
        accounts.changePassword(token, input);
        return ApiResponse.ok(null);
    }
}
