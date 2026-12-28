package com.factor.common.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 业务异常测试
 */
class BusinessExceptionTest {

    @Test
    void testCreateWithMessage() {
        var ex = new BusinessException("Test error message");

        assertEquals("Test error message", ex.getMessage());
        assertNull(ex.getCause());
    }

    @Test
    void testCreateWithMessageAndCause() {
        var cause = new RuntimeException("Original error");
        var ex = new BusinessException("Test error message", cause);

        assertAll("message and cause",
                () -> assertEquals("Test error message", ex.getMessage()),
                () -> assertNotNull(ex.getCause()),
                () -> assertEquals("Original error", ex.getCause().getMessage())
        );
    }

    @Test
    void testMessageBoundaries() {
        assertAll("message boundaries",
                () -> assertNull(new BusinessException(null).getMessage()),
                () -> assertEquals("", new BusinessException("").getMessage()),
                () -> assertNull(new BusinessException("Test error", null).getCause())
        );
    }

    @Test
    void testExceptionInheritance() {
        assertInstanceOf(RuntimeException.class, new BusinessException("Test error"));
    }

    @Test
    void testThrowAndCatch() {
        assertThrows(BusinessException.class, () -> { throw new BusinessException("Test throw"); });
    }

    @Test
    void testNestedCauseChain() {
        var level1 = new RuntimeException("Level 1");
        var level2 = new RuntimeException("Level 2", level1);
        var level3 = new RuntimeException("Level 3", level2);
        var ex = new BusinessException("Top level", level3);

        assertAll("nested cause chain",
                () -> assertEquals("Top level", ex.getMessage()),
                () -> assertEquals("Level 3", ex.getCause().getMessage()),
                () -> assertEquals("Level 2", ex.getCause().getCause().getMessage()),
                () -> assertEquals("Level 1", ex.getCause().getCause().getCause().getMessage())
        );
    }

    @Test
    void testStackTrace() {
        var ex = new BusinessException("Test stacktrace");

        assertNotNull(ex.getStackTrace());
        assertTrue(ex.getStackTrace().length > 0);
    }

    @Test
    void testToString() {
        var ex = new BusinessException("Test toString");

        String str = ex.toString();
        assertAll("toString",
                () -> assertTrue(str.contains("BusinessException")),
                () -> assertTrue(str.contains("Test toString"))
        );
    }

    @Test
    void testSpecialMessageContent() {
        String longMsg = "This is a very long error message that contains a lot of text";
        String specialMsg = "Error: 中文测试 @$%^&*()_+{}[]|\\:;\"'<>,.?/~`";

        assertAll("special message content",
                () -> assertEquals(longMsg, new BusinessException(longMsg).getMessage()),
                () -> assertEquals(specialMsg, new BusinessException(specialMsg).getMessage())
        );
    }
}
