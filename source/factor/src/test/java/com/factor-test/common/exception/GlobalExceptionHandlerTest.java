package com.factor.common.exception;

import com.factor.common.api.ApiResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    // ==================== handleBusinessException ====================

    @ParameterizedTest(name = "[{index}] BusinessException: message={0}")
    @MethodSource("exceptionMessageProvider")
    void handleBusinessException(String message, String expectedMessage) {
        var ex = new BusinessException(message);

        ResponseEntity<ApiResponse<Void>> response = handler.handleBusinessException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertFalse(body.success());
        assertEquals(expectedMessage, body.message());
    }

    // ==================== handleIllegalArgumentException ====================

    @ParameterizedTest(name = "[{index}] IllegalArgumentException: message={0}")
    @MethodSource("exceptionMessageProvider")
    void handleIllegalArgumentException(String message, String expectedMessage) {
        var ex = new IllegalArgumentException(message);

        ResponseEntity<ApiResponse<Void>> response = handler.handleIllegalArgumentException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertFalse(body.success());
        assertEquals(expectedMessage, body.message());
    }

    // ==================== handleUnexpectedException ====================

    @ParameterizedTest(name = "[{index}] Unexpected Exception: message={0}")
    @MethodSource("exceptionMessageProvider")
    void handleUnexpectedException(String message, String expectedMessage) {
        var ex = new Exception(message);

        ResponseEntity<ApiResponse<Void>> response = handler.handleUnexpectedException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertFalse(body.success());
        assertEquals("Internal server error: " + expectedMessage, body.message());
    }

    @Test
    void handleUnexpectedException_withCauseMessage() {
        // GlobalExceptionHandler 取的是最外层异常的 message，不是 cause
        var cause = new IllegalArgumentException("根本原因: 参数错误");
        var ex = new Exception("包装异常", cause);

        ResponseEntity<ApiResponse<Void>> response = handler.handleUnexpectedException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertFalse(body.success());
        assertEquals("Internal server error: 包装异常", body.message());
    }

    @Test
    void handleUnexpectedException_withNestedCause() {
        var rootCause = new IllegalArgumentException("深层根本原因");
        var cause = new Exception("中间原因", rootCause);
        var ex = new Exception("顶层异常", cause);

        ResponseEntity<ApiResponse<Void>> response = handler.handleUnexpectedException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertFalse(body.success());
        assertEquals("Internal server error: 顶层异常", body.message());
    }

    @Test
    void handleUnexpectedException_withAllNullMessages() {
        var cause = new Exception((String) null);
        var ex = new Exception((String) null, cause);

        ResponseEntity<ApiResponse<Void>> response = handler.handleUnexpectedException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertFalse(body.success());
        assertEquals("Internal server error: Exception", body.message());
    }

    static Stream<Arguments> exceptionMessageProvider() {
        return Stream.of(
                Arguments.of("用户不存在", "用户不存在"),
                Arguments.of("", ""),
                Arguments.of(null, null)
        );
    }
}
