package com.example.advisor.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Data
@ConfigurationProperties(prefix = "model-gateway")
public class ModelGatewayProperties {

    private String baseUrl = "http://localhost:11435";
    private String apiKey = "";
    private String model = "qwen3:8b";
    private Duration connectTimeout = Duration.ofSeconds(10);
    private Duration readTimeout = Duration.ofSeconds(180);
    private double temperature = 0.2D;
    private int maxTokens = 1536;
}
