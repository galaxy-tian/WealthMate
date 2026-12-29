package com.example.advisor.auth.config;

import com.example.advisor.auth.entity.SysOperationLog;
import com.example.advisor.auth.service.OperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class OperationLogInterceptor implements HandlerInterceptor {

    private final OperationLogService operationLogService;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!shouldRecord(request)) {
            return;
        }
        SysOperationLog operationLog = new SysOperationLog();
        operationLog.setUserId(resolveUserId(request));
        operationLog.setOperation(resolveOperation(request));
        operationLog.setModule(resolveModule(request));
        operationLog.setRequestUri(request.getRequestURI());
        operationLog.setRequestMethod(request.getMethod());
        operationLog.setIp(resolveIp(request));
        boolean rejected = request.getAttribute("settlementRejected") != null;
        Object businessCode = request.getAttribute("businessRejected");
        operationLog.setResult(response.getStatus() >= 400 || businessCode != null || rejected || ex != null ? "FAIL" : "SUCCESS");
        operationLog.setErrorMessage(rejected ? "交割回报被拒绝" : businessCode != null ? "业务拒绝：" + businessCode : ex == null ? null : truncate(ex.getMessage(), 500));
        operationLogService.record(operationLog);
    }

    private boolean shouldRecord(HttpServletRequest request) {
        String method = request.getMethod();
        return !"GET".equalsIgnoreCase(method)
                && request.getRequestURI() != null
                && request.getRequestURI().startsWith("/api/");
    }

    private Long resolveUserId(HttpServletRequest request) {
        if (request.getAttribute("operator") instanceof com.example.advisor.auth.service.impl.WorkspaceAccess.Actor actor)
            return actor.id();
        String userId = request.getHeader("X-User-Id");
        if (!StringUtils.hasText(userId)) {
            return null;
        }
        try {
            return Long.valueOf(userId);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String resolveOperation(HttpServletRequest request) {
        Object report = request.getAttribute("settlementReport");
        return request.getMethod() + " " + request.getRequestURI() + (report == null ? "" : " " + report);
    }

    private String resolveModule(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (!StringUtils.hasText(uri)) {
            return "unknown";
        }
        String[] parts = uri.split("/");
        return parts.length > 2 ? parts[2] : "unknown";
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        return StringUtils.hasText(realIp) ? realIp : request.getRemoteAddr();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
