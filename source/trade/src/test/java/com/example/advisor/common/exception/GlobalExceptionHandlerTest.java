package com.example.advisor.common.exception;

import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void permissionDeniedDoesNotChangeIdentityOrReturnSuccess() {
        var http = new MockHttpServletResponse();
        var result = handler.handleBusinessException(new BusinessException(403, "restricted"), http);
        assertEquals(403, http.getStatus());
        assertEquals(403, result.getCode());
        assertFalse(result.isSuccess());
        assertEquals("当前账号无权访问该页面。", result.getMessage());
    }

    @Test
    void handleBusinessExceptionReturnsUnifiedStructure() {
        ApiResponse<Void> response = handler.handleBusinessException(new BusinessException(400, "业务异常"), new MockHttpServletResponse());

        assertFalse(response.isSuccess());
        assertEquals(400, response.getCode());
        assertEquals("业务异常", response.getMessage());
    }

    @Test
    void handleHttpMessageNotReadableExceptionReturnsCode400() {
        ApiResponse<Void> response = handler.handleHttpMessageNotReadableException(
                new HttpMessageNotReadableException("json parse error"));

        assertFalse(response.isSuccess());
        assertEquals(400, response.getCode());
        assertNotNull(response.getMessage());
    }

    @Test
    void handleBindExceptionReturnsFieldValidationMessage() {
        BindException exception = new BindException(new Object(), "request");
        exception.addError(new FieldError("request", "name", "name required"));

        ApiResponse<Void> response = handler.handleBindException(exception);

        assertFalse(response.isSuccess());
        assertEquals(400, response.getCode());
        assertEquals("name required", response.getMessage());
    }

    @Test
    void handleConstraintViolationExceptionReturnsViolationMessage() {
        ApiResponse<Void> response = handler.handleConstraintViolationException(
                new ConstraintViolationException("page must be greater than 0", java.util.Set.of()));

        assertFalse(response.isSuccess());
        assertEquals(400, response.getCode());
        assertEquals("page must be greater than 0", response.getMessage());
    }

    @Test
    void handleAsyncRequestNotUsableExceptionDoesNotWriteErrorBody() {
        assertDoesNotThrow(() -> handler.handleAsyncRequestNotUsableException(
                new AsyncRequestNotUsableException("ServletOutputStream failed to write")));
    }

    @Test
    void handleNoResourceFoundExceptionReturnsCode404() {
        ApiResponse<Void> response = handler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/api/behavior-events"));

        assertFalse(response.isSuccess());
        assertEquals(404, response.getCode());
        assertNotNull(response.getMessage());
    }

    @Test
    void handleExceptionReturnsCode500() {
        ApiResponse<Void> response = handler.handleException(new RuntimeException("boom"));

        assertFalse(response.isSuccess());
        assertEquals(500, response.getCode());
        assertNotNull(response.getMessage());
    }
}
