package com.example.advisor.ai.client;

import com.example.advisor.ai.config.DifyProperties;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.ai.service.impl.AiConversationServiceImpl;
import com.example.advisor.ai.service.impl.AiChatServiceImpl;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class DifyStreamingClientContextTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(DifyClientContextConfiguration.class)
            .withPropertyValues(
                    "dify.base-url=http://localhost:8090",
                    "dify.api-key=",
                    "dify.connect-timeout=10s",
                    "dify.read-timeout=300s");

    @Test
    void createsDifyChatRestClientAndInjectsAiChatService() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(DifyChatRestClient.class);
            assertThat(context).hasSingleBean(DifyChatClient.class);
            assertThat(context).hasSingleBean(AiChatServiceImpl.class);
            assertThat(context.getBean(DifyChatClient.class)).isSameAs(context.getBean(DifyChatRestClient.class));
            assertThat(context.getBean(AiChatServiceImpl.class)).isNotNull();
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(DifyProperties.class)
    @Import({DifyChatRestClient.class, AiChatServiceImpl.class})
    static class DifyClientContextConfiguration {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        ClientIdentityResolver clientIdentityResolver() {
            return mock(ClientIdentityResolver.class);
        }

        @Bean
        PortfolioDiagnosisService portfolioDiagnosisService() {
            return mock(PortfolioDiagnosisService.class);
        }

        @Bean
        AiAdvisoryAnalysisService aiAdvisoryAnalysisService() {
            return mock(AiAdvisoryAnalysisService.class);
        }

        @Bean
        AiRiskContextService aiRiskContextService() {
            return mock(AiRiskContextService.class);
        }

        @Bean
        AiConversationServiceImpl aiConversationService() {
            return mock(AiConversationServiceImpl.class);
        }

        @Bean
        TradeOrderMapper tradeOrderMapper() {
            return mock(TradeOrderMapper.class);
        }

        @Bean
        TradeOrderItemMapper tradeOrderItemMapper() {
            return mock(TradeOrderItemMapper.class);
        }

        @Bean
        WealthAccountMapper wealthAccountMapper() {
            return mock(WealthAccountMapper.class);
        }

        @Bean
        AccountPositionMapper accountPositionMapper() {
            return mock(AccountPositionMapper.class);
        }

        @Bean
        PortfolioProductMapper portfolioProductMapper() {
            return mock(PortfolioProductMapper.class);
        }

        @Bean
        FundMapper fundMapper() {
            return mock(FundMapper.class);
        }
    }
}
