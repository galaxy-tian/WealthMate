package com.example.advisor.auth.service.impl;

import com.example.advisor.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.List;
import java.util.Set;

@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
public class WorkspaceAccess implements WebMvcConfigurer {
    private final SimpleTokenStore tokens;
    private final JdbcTemplate db;
    private static final Set<String> ADMIN = Set.of("ADMIN", "SUPER_ADMIN");
    private static final Set<String> OPS = Set.of("OPERATOR", "TRADER", "OPERATION", "OPERATIONS", "OPERATION_ADMIN",
            "TRADE_OPERATOR", "PRODUCT_OPERATOR", "RISK_OPERATOR");
    private static final Set<String> RESEARCH = Set.of("RESEARCH", "RESEARCHER", "ANALYST", "INVESTMENT_RESEARCH",
            "INVEST_RESEARCH", "FACTOR_ANALYST", "PORTFOLIO_MANAGER");
    private static final Set<String> CLIENT = Set.of("CLIENT", "CUSTOMER");

    public record Actor(Long id, String name) {}
    public static Actor operator() {
        var attributes=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(attributes!=null && attributes.getAttribute("operator",0) instanceof Actor actor) return actor;
        return null;
    }
    public static Actor requireOperator() {
        Actor actor = operator();
        if (actor == null) throw new BusinessException(403, "当前账号无权访问该页面。");
        return actor;
    }
    public static void requireReviewer() {
        var attributes = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attributes == null || !Boolean.TRUE.equals(attributes.getAttribute("rebalanceReviewer", 0)))
            throw new BusinessException(403, "当前账号无权访问该页面。");
    }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(require(ADMIN)).addPathPatterns("/api/system/**");
        registry.addInterceptor(require(OPS)).addPathPatterns("/api/operation/**", "/api/customer-kyc/**",
                "/api/customers/**", "/api/investment-agreements/**", "/api/agreement-templates/**", "/api/suitability-checks/**", "/api/strategies/**",
                "/api/backtests/**", "/api/strategy-monitor/**", "/api/monitor-rules/**", "/api/strategy-rebalance-records/**", "/api/strategy-backtests/**", "/api/strategy-warnings/**", "/api/strategy-holdings/**",
                "/api/strategy-scores/**", "/api/portfolio-product-audits/**", "/api/product-approvals/**",
                "/api/portfolio-product-disclosures/**", "/api/product-disclosures/**",
                "/api/rebalance-approvals/**", "/api/rebalance-tasks/**", "/api/account-rebalances/**",
                "/api/error-tasks/**", "/api/error-trades/**", "/api/settlements/**", "/api/trades/**",
                "/api/trade-orders/**", "/api/delivery-orders/**");
        registry.addInterceptor(require(OPS)).addPathPatterns("/api/wealth-accounts", "/api/wealth-accounts/**");
        registry.addInterceptor(require(OPS)).addPathPatterns("/api/portfolio-products/**", "/api/portfolio-holdings/**");
        registry.addInterceptor(require(RESEARCH)).addPathPatterns("/api/research-baskets/**");
        registry.addInterceptor(require(CLIENT)).addPathPatterns("/api/client/**", "/api/client-reports/**")
                .excludePathPatterns("/api/client/products/**");
    }

    private HandlerInterceptor require(Set<String> allowed) {
        return new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
                if ("OPTIONS".equals(req.getMethod())) return true;
                Long id = tokens.resolve(req.getHeader("Authorization"));
                if (id == null) throw new BusinessException(401, "请先登录");
                List<String> roles = db.queryForList("""
                    SELECT UPPER(r.role_code) FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id
                    JOIN ua_user u ON u.id=ur.user_id WHERE ur.user_id=? AND u.status=1 AND r.status=1
                    """, String.class, id);
                if (allowed==OPS && roles.stream().anyMatch(CLIENT::contains) && "GET".equals(req.getMethod())
                        && Set.of("/api/customer-kyc/questions","/api/customer-kyc/options").contains(req.getRequestURI())) return true;
                if (roles.stream().anyMatch(allowed::contains) || (allowed != CLIENT && roles.stream().anyMatch(ADMIN::contains))) {
                    if (allowed==OPS && !"GET".equals(req.getMethod())) {
                        String name=db.queryForObject("SELECT COALESCE(display_name,username) FROM ua_user WHERE id=?",String.class,id);
                        req.setAttribute("operator",new Actor(id,name));
                        req.setAttribute("rebalanceReviewer", roles.stream().anyMatch(role -> ADMIN.contains(role)
                                || "RISK_OPERATOR".equals(role) || "OPERATION_ADMIN".equals(role)));
                    }
                    return true;
                }
                if (allowed == OPS && roles.stream().anyMatch(CLIENT::contains) && req.getRequestURI().startsWith("/api/wealth-accounts")) {
                    Long customer = db.queryForObject("SELECT customer_id FROM ua_user WHERE id=?", Long.class, id);
                    if (customer != null && "GET".equals(req.getMethod())) {
                        String path = req.getRequestURI();
                        if (path.equals("/api/wealth-accounts") && String.valueOf(customer).equals(req.getParameter("customerId"))
                                && req.getParameterValues("customerId").length == 1) return true;
                        if (path.equals("/api/wealth-accounts/customer/" + customer)) return true;
                        if (path.matches("/api/wealth-accounts/[0-9]{1,18}(/positions|/holdings)?") && Boolean.TRUE.equals(db.queryForObject(
                                "SELECT EXISTS(SELECT 1 FROM wealth_account WHERE id=? AND customer_id=?)", Boolean.class,
                                Long.valueOf(path.split("/")[3]), customer))) return true;
                    }
                    if (customer != null && "POST".equals(req.getMethod()) && req.getRequestURI().equals("/api/wealth-accounts/open")) {
                        req.setAttribute("boundCustomer", customer);
                        return true;
                    }
                }
                // Client and research views can only read published composition and chart data.
                if (!roles.isEmpty() && "GET".equals(req.getMethod())) {
                    String uri=req.getRequestURI();
                    String productId=null;
                    if(uri.matches("/api/portfolio-products/[0-9]+/(funds|charts|performance-summary|nav|return|risk|performance)")) {
                        productId=uri.split("/")[3];
                    } else if (uri.equals("/api/portfolio-holdings")) {
                        productId=req.getParameter("productId");
                    }
                    if (productId!=null && productId.matches("[0-9]{1,18}") && Boolean.TRUE.equals(db.queryForObject(
                            "SELECT EXISTS(SELECT 1 FROM portfolio_product WHERE id=? AND status='LISTED')",Boolean.class,Long.valueOf(productId)))) return true;
                }
                throw new BusinessException(403, "当前账号无权访问该页面。");
            }
        };
    }
}
