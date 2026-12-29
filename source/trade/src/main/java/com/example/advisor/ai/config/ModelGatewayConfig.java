package com.example.advisor.ai.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ModelGatewayProperties.class)
public class ModelGatewayConfig {
}
