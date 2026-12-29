package com.example.advisor.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Data
@ConfigurationProperties(prefix = "dify")
public class DifyProperties {

    private String baseUrl = "http://localhost:8090";
    private String apiKey = "";
    private Duration connectTimeout = Duration.ofSeconds(10);
    private Duration readTimeout = Duration.ofSeconds(300);
}
