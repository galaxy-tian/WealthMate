package com.factor.common.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * API响应模型测试
 */
class ApiResponseTest {

    @Test
    void testOkWithData() {
        ApiResponse<String> response = ApiResponse.ok("test data");

        assertAll("ok with data",
                () -> assertTrue(response.success()),
                () -> assertEquals("OK", response.message()),
                () -> assertEquals("test data", response.data()),
                () -> assertNull(response.traceId())
        );
    }

    @Test
    void testOkWithMessage() {
        ApiResponse<String> response = ApiResponse.ok("Success", "test data");

        assertAll("ok with message",
                () -> assertTrue(response.success()),
                () -> assertEquals("Success", response.message()),
                () -> assertEquals("test data", response.data()),
                () -> assertNull(response.traceId())
        );
    }

    @Test
    void testOkWithNullData() {
        ApiResponse<Void> response = ApiResponse.ok(null);

        assertAll("ok with null data",
                () -> assertTrue(response.success()),
                () -> assertEquals("OK", response.message()),
                () -> assertNull(response.data())
        );
    }

    @Test
    void testOkWithEmptyMessage() {
        ApiResponse<String> response = ApiResponse.ok("", "test data");

        assertAll("ok with empty message",
                () -> assertTrue(response.success()),
                () -> assertEquals("", response.message()),
                () -> assertEquals("test data", response.data())
        );
    }

    @Test
    void testFail() {
        ApiResponse<Void> response = ApiResponse.fail("Error occurred");

        assertAll("fail",
                () -> assertFalse(response.success()),
                () -> assertEquals("Error occurred", response.message()),
                () -> assertNull(response.data()),
                () -> assertNull(response.traceId())
        );
    }

    @Test
    void testFailWithEmptyMessage() {
        ApiResponse<Void> response = ApiResponse.fail("");

        assertAll("fail with empty message",
                () -> assertFalse(response.success()),
                () -> assertEquals("", response.message()),
                () -> assertNull(response.data())
        );
    }

    @Test
    void testDataTypes() {
        assertAll("data types",
                () -> assertEquals("test data", ApiResponse.ok("test data").data()),
                () -> assertEquals(123, ApiResponse.<Integer>ok(123).data()),
                () -> assertTrue(ApiResponse.<Boolean>ok(true).data()),
                () -> assertNotNull(ApiResponse.ok(new String[]{"a", "b"}).data())
        );
    }

    @Test
    void testCustomDataObject() {
        var data = new TestData("name", 123);
        ApiResponse<TestData> response = ApiResponse.ok(data);

        assertAll("custom data object",
                () -> assertTrue(response.success()),
                () -> assertEquals("name", response.data().name),
                () -> assertEquals(123, response.data().value)
        );
    }

    @Test
    void testEquality() {
        assertEquals(ApiResponse.ok("data"), ApiResponse.ok("data"));
        assertEquals(ApiResponse.ok("data").hashCode(), ApiResponse.ok("data").hashCode());
    }

    @Test
    void testToString() {
        String str = ApiResponse.ok("test data").toString();

        assertAll("toString",
                () -> assertTrue(str.contains("true")),
                () -> assertTrue(str.contains("OK")),
                () -> assertTrue(str.contains("test data"))
        );
    }

    private record TestData(String name, int value) {}
}
