package com.example.advisor.config;

import com.example.advisor.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@ConditionalOnProperty(name="advisor.unified",havingValue="true")
public class UnifiedMarketOwnership implements WebMvcConfigurer {
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
                if (!java.util.Set.of("GET","HEAD","OPTIONS").contains(req.getMethod())) {
                    throw new BusinessException(403,"请从因子管理子系统发布因子，交易端读取统一结果");
                }
                return true;
            }
        }).addPathPatterns("/api/factors/**","/api/factor-values/**","/api/derived-factors/**","/api/style-factors/**","/api/style-profiles/**")
          .excludePathPatterns("/api/derived-factors/preview","/api/derived-factors/validate");
    }
}
