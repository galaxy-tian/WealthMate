package com.factor.interfaces.rest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.Set;

@Configuration
public class WorkspacePolicy implements WebMvcConfigurer {
    private final JdbcTemplate db;
    public WorkspacePolicy(JdbcTemplate db) { this.db = db; }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        // Joint mode: gateway has revalidated the current Bearer. No second login or cookie.
        String key=System.getenv("WM_INTERNAL_KEY");
        if(key!=null && !key.isBlank()){
            registry.addInterceptor(new HandlerInterceptor(){
                @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler) throws java.io.IOException {
                    String actor=req.getHeader("X-WealthMate-Actor");
                    String path=req.getRequestURI();
                    if(!req.getRemoteAddr().equals("127.0.0.1") || !key.equals(req.getHeader("X-WealthMate-Internal"))
                       || actor==null || !actor.matches("[1-9][0-9]{0,17}")){
                        res.sendError(401); return false;
                    }
                    if(path.startsWith("/api/admin/") || path.startsWith("/api/trader/") || path.startsWith("/api/auth/")){
                        res.sendError(403);return false;
                    }
                    req.setAttribute("actorId", Long.valueOf(actor));
                    return true;
                }
            }).addPathPatterns("/api/**");
            return;
        }
        registry.addInterceptor(grant(Set.of("SYSTEM_ADMIN","RESEARCHER"),false)).addPathPatterns("/api/ai/**");
        registry.addInterceptor(grant(Set.of("SYSTEM_ADMIN"),false)).addPathPatterns("/api/admin/**");
        registry.addInterceptor(grant(Set.of("SYSTEM_ADMIN","TRADER"),false)).addPathPatterns("/api/trader/**");
        registry.addInterceptor(grant(Set.of("SYSTEM_ADMIN","RESEARCHER"),false)).addPathPatterns("/api/handoff", "/api/handoff/**");
        registry.addInterceptor(grant(Set.of("SYSTEM_ADMIN","RESEARCHER"),true)).addPathPatterns("/api/factors/**");
    }
    private HandlerInterceptor grant(Set<String> roles, boolean readable) {
        return new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler) throws java.io.IOException {
                if (req.getMethod().equals("OPTIONS")) return true;
                var session=req.getSession(false);
                Object actor=session==null ? null : session.getAttribute("actorId");
                var types=actor==null ? java.util.List.<String>of() : db.queryForList(
                    "SELECT user_type FROM account WHERE enabled=1 AND id=?",String.class,actor);
                if (!types.isEmpty() && ((readable && req.getMethod().equals("GET")) || roles.contains(types.get(0)))) { req.setAttribute("actorId", Long.valueOf(actor.toString())); return true; }
                res.setStatus(types.isEmpty()?401:403);
                res.setContentType("application/json;charset=UTF-8");
                String message=types.isEmpty()?"请先登录":"当前账号无权访问该页面。";
                res.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
                return false;
            }
        };
    }
}
