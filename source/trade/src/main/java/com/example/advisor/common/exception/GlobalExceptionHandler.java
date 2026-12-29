package com.example.advisor.common.exception;

import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.util.Objects;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> handleBusinessException(BusinessException ex, jakarta.servlet.http.HttpServletResponse response) {
        var context = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (context != null) context.setAttribute("businessRejected", ex.getCode(), 0);
        if (context != null && context.getAttribute("settlementReport", 0) != null)
            context.setAttribute("settlementRejected", true, 0);
        if (ex.getCode() == 403) {
            response.setStatus(403);
            return ApiResponse.fail(403, "当前账号无权访问该页面。");
        }
        if (ex.getCode() == 401) response.setStatus(401);
        log.warn("业务异常: code={}, message={}", ex.getCode(), ex.getMessage(), ex);
        return ApiResponse.fail(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResponse<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        log.warn("请求参数校验异常", ex);
        return ApiResponse.fail(400, extractMessage(ex.getBindingResult().getFieldError()));
    }

    @ExceptionHandler(BindException.class)
    public ApiResponse<Void> handleBindException(BindException ex) {
        log.warn("请求参数绑定异常", ex);
        return ApiResponse.fail(400, extractMessage(ex.getBindingResult().getFieldError()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ApiResponse<Void> handleConstraintViolationException(ConstraintViolationException ex) {
        log.warn("请求参数约束异常", ex);
        return ApiResponse.fail(400, ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ApiResponse<Void> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        log.warn("请求体 JSON 解析异常", ex);
        return ApiResponse.fail("400", "请求体 JSON 格式错误");
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncRequestNotUsableException(AsyncRequestNotUsableException ex) {
        log.warn("客户端连接已断开，停止写出响应: {}", ex.getMessage());
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(NoResourceFoundException.class)
    public ApiResponse<Void> handleNoResourceFoundException(NoResourceFoundException ex) {
        log.warn("请求资源不存在: {}", ex.getResourcePath());
        return ApiResponse.fail(404, "资源不存在");
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception ex) {
        log.error("系统异常", ex);
        return ApiResponse.fail(500, "系统繁忙，请稍后重试");
    }

    private String extractMessage(FieldError fieldError) {
        return Objects.nonNull(fieldError) ? fieldError.getDefaultMessage() : "请求参数校验失败";
    }
}
