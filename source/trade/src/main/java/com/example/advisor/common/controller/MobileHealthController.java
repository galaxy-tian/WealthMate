package com.example.advisor.common.controller;

import com.example.advisor.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mobile")
public class MobileHealthController {

    private final Environment environment;

    @GetMapping("/health")
    public ApiResponse<Map<String, String>> health() {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("service", "robo-advisor-backend");
        data.put("profile", resolveProfile());
        return ApiResponse.<Map<String, String>>builder()
                .success(true)
                .code(0)
                .message("ok")
                .data(data)
                .build();
    }

    private String resolveProfile() {
        String[] activeProfiles = environment.getActiveProfiles();
        if (activeProfiles.length > 0) {
            return String.join(",", activeProfiles);
        }
        String[] defaultProfiles = environment.getDefaultProfiles();
        return defaultProfiles.length > 0 ? String.join(",", defaultProfiles) : "default";
    }
}
