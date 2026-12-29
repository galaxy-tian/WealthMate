package com.example.advisor;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan({
        "com.example.advisor.auth.mapper",
        "com.example.advisor.fund.mapper",
        "com.example.advisor.factor.mapper",
        "com.example.advisor.strategy.mapper",
        "com.example.advisor.portfolio.mapper",
        "com.example.advisor.trade.mapper",
        "com.example.advisor.customer.mapper",
        "com.example.advisor.suitability.mapper",
        "com.example.advisor.agreement.mapper",
        "com.example.advisor.client.mapper",
        "com.example.advisor.ai.mapper"
})
@SpringBootApplication
public class AdvisorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdvisorApplication.class, args);
    }
}
