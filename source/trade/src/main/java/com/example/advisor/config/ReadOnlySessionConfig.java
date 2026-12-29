package com.example.advisor.config;

import com.example.advisor.common.api.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.util.Set;

/** Only the dedicated viewer may run without operation logging or the channel worker. */
@Configuration(proxyBeanMethods = false)
@Profile("readonly")
@RequiredArgsConstructor
public class ReadOnlySessionConfig implements WebMvcConfigurer, HandlerInterceptor {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    @PostConstruct
    void verifyDatabase() {
        Integer verified = db.queryForObject("""
                SELECT @@port = 33628 AND @@global.super_read_only = 1 AND @@global.read_only = 1
                   AND DATABASE() = 'advisor_unified_v2' AND CURRENT_USER() LIKE 'viewer-%@127.0.0.1'
                """, Integer.class);
        if (!Integer.valueOf(1).equals(verified)) {
            throw new IllegalStateException("未确认独立只读数据库，拒绝启动。");
        }
    }

    // Match Spring's resolved routes, not user-supplied URL fragments. New actions are denied by default.
    private static final Set<String> READ_POSTS = Set.of(
            "/api/auth/login", "/api/auth/logout",
            "/api/client/purchases/preview", "/api/client/redemptions/preview",
            "/api/derived-factors/preview", "/api/derived-factors/validate",
            "/api/strategies/validate-weights", "/api/strategies/validate-risk",
            "/api/strategies/{strategyId}/rebalance-suggestion", "/api/strategies/{strategyId}/rebalance-simulate",
            "/api/backtests/compare", "/api/portfolio-products/{productId}/validate",
            "/api/wealth-accounts/{wealthAccountId}/deviation-analysis",
            "/api/account-rebalances/{id}/preview", "/api/account-rebalances/{id}/validate",
            "/api/rebalance-tasks/{taskId}/validate", "/api/error-trades/{id}/validate",
            "/api/operation/advice-billing/preview", "/api/operation/trade-channel/calendar",
            "/api/operation/trade-channel/{id}/preview");

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) return true;
        Object mapping = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if ("POST".equals(method) && mapping != null && READ_POSTS.contains(mapping.toString())) return true;

        // The three web clients display the business error from the common response envelope.
        response.setContentType("application/json;charset=UTF-8");
        json.writeValue(response.getOutputStream(), ApiResponse.fail(409, "当前为只读模式，未执行此操作。"));
        return false;
    }
}
