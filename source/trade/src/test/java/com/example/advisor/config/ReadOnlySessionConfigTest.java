package com.example.advisor.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ReadOnlySessionConfigTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final ObjectMapper json = new ObjectMapper();
    private final ReadOnlySessionConfig viewer = new ReadOnlySessionConfig(db, json);

    @Test
    void refusesToStartUnlessTheDatabaseCheckPasses() {
        when(db.queryForObject(anyString(), eq(Integer.class))).thenReturn(0, null, 1);
        assertThrows(IllegalStateException.class, viewer::verifyDatabase);
        assertThrows(IllegalStateException.class, viewer::verifyDatabase);
        assertDoesNotThrow(viewer::verifyDatabase);
    }

    @Test
    void allowsReadsInMemoryAuthenticationAndPreviews() throws IOException {
        for (String action : List.of("GET /api/system/users", "HEAD /api/mobile/health", "OPTIONS /api/client/products",
                "POST /api/auth/login", "POST /api/auth/logout", "POST /api/backtests/compare",
                "POST /api/client/purchases/preview", "POST /api/account-rebalances/{id}/preview")) {
            assertTrue(viewer.preHandle(request(action), new MockHttpServletResponse(), this), action);
        }
    }

    @Test
    void rejectsMutationsAndUnknownActionsWithoutTouchingTheDatabase() throws IOException {
        for (String action : List.of("POST /api/client/purchases", "POST /api/rebalance-tasks/{taskId}/approve",
                "POST /api/operation/handoff/sync", "PUT /api/system/users/{id}", "PATCH /api/auth/login",
                "DELETE /api/me/watchlist", "POST /api/future/preview", "POST /api/new")) {
            var response = new MockHttpServletResponse();
            assertFalse(viewer.preHandle(request(action), response, this), action);
            var result = json.readTree(response.getContentAsByteArray());
            assertFalse(result.get("success").asBoolean());
            assertEquals(409, result.get("code").asInt());
            assertTrue(result.get("message").asText().contains("只读"));
        }
        verifyNoInteractions(db);
    }

    private MockHttpServletRequest request(String action) {
        String[] parts = action.split(" ");
        var request = new MockHttpServletRequest(parts[0], parts[1]);
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, parts[1]);
        return request;
    }
}
