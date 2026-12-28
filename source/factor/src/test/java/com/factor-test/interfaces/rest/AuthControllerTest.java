package com.factor.interfaces.rest;

import com.factor.application.auth.AuthApplicationService;
import com.factor.common.api.ApiResponse;
import com.factor.domain.auth.Account;
import com.factor.domain.auth.AuthSession;
import com.factor.domain.auth.PermissionCode;
import com.factor.domain.auth.Role;
import com.factor.domain.auth.RoleScope;
import com.factor.domain.auth.UserType;
import com.factor.interfaces.rest.dto.LoginRequest;
import com.factor.interfaces.rest.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthApplicationService authApplicationService;

    @InjectMocks
    private AuthController authController;

    private AuthSession mockSession;

    @BeforeEach
    void setUp() {
        Account account = new Account("1", "testuser", "password", "测试用户", UserType.TRADER, "role1", "tenant1", true);
        Role role = new Role("role1", "TRADER_ROLE", "交易员角色", UserType.TRADER, RoleScope.BUSINESS,
                List.of(PermissionCode.TRADE_ORDER_VIEW), false);
        mockSession = new AuthSession("token-123", account, role, List.of());
    }

    @Test
    void login_shouldReturnSuccess_whenCredentialsAreCorrect() {
        LoginRequest request = new LoginRequest("testuser", "password", "TRADER");

        when(authApplicationService.login("testuser", "password", "TRADER"))
                .thenReturn(mockSession);

        ApiResponse<LoginVO> response = authController.login(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("OK", response.message());
        assertNotNull(response.data());
        assertEquals("token-123", response.data().token());
    }

    @Test
    void login_shouldThrowException_whenCredentialsAreWrong() {
        LoginRequest request = new LoginRequest("wronguser", "wrongpass", "TRADER");

        when(authApplicationService.login(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("用户名或密码错误"));

        assertThrows(RuntimeException.class, () -> authController.login(request));
    }

    @Test
    void login_shouldReturnToken_whenLoginSuccess() {
        LoginRequest request = new LoginRequest("admin", "admin123", "SYSTEM_ADMIN");

        when(authApplicationService.login("admin", "admin123", "SYSTEM_ADMIN"))
                .thenReturn(mockSession);

        ApiResponse<LoginVO> response = authController.login(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertNotNull(response.data().token());
        assertEquals("token-123", response.data().token());
    }
}