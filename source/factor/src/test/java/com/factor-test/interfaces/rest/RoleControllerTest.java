package com.factor.interfaces.rest;

import com.factor.application.auth.RoleApplicationService;
import com.factor.common.api.ApiResponse;
import com.factor.domain.auth.PermissionCode;
import com.factor.domain.auth.Role;
import com.factor.domain.auth.RoleScope;
import com.factor.domain.auth.UserType;
import com.factor.interfaces.rest.dto.RoleUpsertRequest;
import com.factor.interfaces.rest.vo.RoleVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleControllerTest {

    @Mock
    private RoleApplicationService roleApplicationService;

    @InjectMocks
    private RoleController roleController;

    private Role mockRole;
    private RoleUpsertRequest mockRequest;

    @BeforeEach
    void setUp() {
        mockRole = new Role("role1", "TEST_ROLE", "测试角色", UserType.TRADER,
                RoleScope.BUSINESS, List.of(PermissionCode.TRADE_ORDER_VIEW), false);
        mockRequest = new RoleUpsertRequest("TEST_ROLE", "测试角色", "TRADER",
                "BUSINESS", List.of("TRADE_ORDER_VIEW"), false);
    }

    // ==================== list 测试 ====================

    @Test
    void list_shouldReturnAllRoles() {
        when(roleApplicationService.listRoles()).thenReturn(List.of(mockRole));

        ApiResponse<List<RoleVO>> response = roleController.list();

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
        assertEquals("TEST_ROLE", response.data().get(0).code());
    }

    @Test
    void list_shouldReturnEmptyList_whenNoRoles() {
        when(roleApplicationService.listRoles()).thenReturn(List.of());

        ApiResponse<List<RoleVO>> response = roleController.list();

        assertNotNull(response);
        assertTrue(response.success());
        assertTrue(response.data().isEmpty());
    }

    // ==================== template 测试 ====================

    @Test
    void template_shouldReturnPermissions_forTrader() {
        List<PermissionCode> permissions = List.of(
                PermissionCode.TRADE_ORDER_VIEW,
                PermissionCode.PORTFOLIO_VIEW
        );
        when(roleApplicationService.listTemplatePermissions("TRADER")).thenReturn(permissions);

        ApiResponse<List<PermissionCode>> response = roleController.template("TRADER");

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(2, response.data().size());
    }

    @Test
    void template_shouldReturnPermissions_forSystemAdmin() {
        List<PermissionCode> permissions = List.of(PermissionCode.values());
        when(roleApplicationService.listTemplatePermissions("SYSTEM_ADMIN")).thenReturn(permissions);

        ApiResponse<List<PermissionCode>> response = roleController.template("SYSTEM_ADMIN");

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(PermissionCode.values().length, response.data().size());
    }

    // ==================== create 测试 ====================

    @Test
    void create_shouldCreateAndReturn() {
        when(roleApplicationService.createRole(any(Role.class))).thenReturn(mockRole);

        ApiResponse<RoleVO> response = roleController.create(mockRequest);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("TEST_ROLE", response.data().code());
        verify(roleApplicationService, times(1)).createRole(any(Role.class));
    }

    // ==================== update 测试 ====================

    @Test
    void update_shouldUpdateAndReturn() {
        when(roleApplicationService.updateRole(anyString(), any(Role.class))).thenReturn(mockRole);

        ApiResponse<RoleVO> response = roleController.update("role1", mockRequest);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("TEST_ROLE", response.data().code());
        verify(roleApplicationService, times(1)).updateRole(anyString(), any(Role.class));
    }

    // ==================== delete 测试 ====================

    @Test
    void delete_shouldDelete() {
        doNothing().when(roleApplicationService).deleteRole("role1");

        ApiResponse<Void> response = roleController.delete("role1");

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("deleted", response.message());
        verify(roleApplicationService, times(1)).deleteRole("role1");
    }
}