package com.example.advisor.auth.service.impl;

import com.example.advisor.auth.dto.AssignRolesRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysUserSaveRequest;
import com.example.advisor.auth.entity.SysRole;
import com.example.advisor.auth.entity.SysUser;
import com.example.advisor.auth.entity.SysUserRole;
import com.example.advisor.auth.mapper.SysRoleMapper;
import com.example.advisor.auth.mapper.SysUserMapper;
import com.example.advisor.auth.mapper.SysUserRoleMapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SystemUserServiceImplTest {
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final SysRoleMapper roles = mock(SysRoleMapper.class);
    private final SysUserRoleMapper links = mock(SysUserRoleMapper.class);
    private final CustomerMapper customers = mock(CustomerMapper.class);
    private final SimpleTokenStore sessions = new SimpleTokenStore();
    private final SysUser user = new SysUser();
    private final SystemUserServiceImpl service = new SystemUserServiceImpl(users, roles, links,
            new AuthQueryHelper(links, roles, null, null, null, null), sessions,
            new ClientIdentityResolver(sessions, users, customers));
    private final String first = sessions.issue(7L);
    private final String second = sessions.issue(7L);
    private final String other = sessions.issue(8L);

    @BeforeEach
    void init() {
        user.setId(7L);
        user.setUsername("person");
        user.setDisplayName("同名客户");
        user.setStatus(1);
        when(users.selectById(7L)).thenReturn(user);
        role(3L, "OPERATOR");
        role(4L, "CLIENT");
    }

    private void role(long id, String code) {
        var role = new SysRole();
        role.setId(id);
        role.setRoleCode(code);
        role.setStatus(1);
        when(roles.selectById(id)).thenReturn(role);
    }

    private void assign(Long... ids) {
        var request = new AssignRolesRequest();
        request.setRoleIds(List.of(ids));
        service.assignRoles(7L, request);
    }

    private void checkSessions(boolean valid) {
        Long expected = valid ? 7L : null;
        assertEquals(expected, sessions.resolve(first));
        assertEquals(expected, sessions.resolve("Bearer " + second));
        assertEquals(8L, sessions.resolve(other));
    }

    @Test
    void unboundClientRejectedBeforeReplacingRoles() {
        var error = assertThrows(BusinessException.class, () -> assign(3L, 4L));
        assertTrue(error.getMessage().contains("注册账户"));
        verifyNoInteractions(links, customers);
        checkSessions(true);
    }

    @Test
    void aliasAndInactiveCustomerCannotGrantClientAccess() {
        role(5L, "CUSTOMER");
        user.setCustomerId(25L);
        Customer inactive = new Customer();
        inactive.setStatus("INACTIVE");
        when(customers.selectById(25L)).thenReturn(inactive);
        assertThrows(BusinessException.class, () -> assign(5L));
        verify(customers).selectById(25L);
        verifyNoInteractions(links);
        checkSessions(true);
    }

    @Test
    void activeBindingAllowsClientAndRevokesOnlyAffectedSessions() {
        user.setCustomerId(25L);
        Customer active = new Customer();
        active.setStatus("ACTIVE");
        when(customers.selectById(25L)).thenReturn(active);
        assign(4L);
        var inserted = ArgumentCaptor.forClass(SysUserRole.class);
        verify(links).insert(inserted.capture());
        assertEquals(4L, inserted.getValue().getRoleId());
        assertEquals(7L, inserted.getValue().getUserId());
        checkSessions(false);
    }

    @Test
    void unchangedRolesDoNotEndSessions() {
        var old = new SysUserRole();
        old.setRoleId(3L);
        when(links.selectList(any())).thenReturn(List.of(old));
        assign(3L);
        verify(links, never()).insert(any(SysUserRole.class));
        checkSessions(true);
    }

    @Test
    void passwordResetReplacesHashAndRevokesSessions() {
        var request = new SysUserSaveRequest();
        request.setUsername(user.getUsername());
        request.setPassword(UUID.randomUUID().toString());
        service.updateUser(7L, request);
        var update = ArgumentCaptor.forClass(SysUser.class);
        verify(users).updateById(update.capture());
        assertTrue(PasswordUtils.matches(request.getPassword(), update.getValue().getPasswordHash()));
        checkSessions(false);
    }

    @Test
    void nameOnlyDoesNotOverwriteCredentialOrBinding() {
        user.setCustomerId(25L);
        user.setPasswordHash("unchanged");
        var request = new SysUserSaveRequest();
        request.setUsername(user.getUsername());
        request.setDisplayName("新显示名");
        service.updateUser(7L, request);
        var update = ArgumentCaptor.forClass(SysUser.class);
        verify(users).updateById(update.capture());
        assertNull(update.getValue().getPasswordHash());
        assertNull(update.getValue().getCustomerId());
        checkSessions(true);
    }

    @Test
    void disabledByEditRevokesSessions() {
        var request = new SysUserSaveRequest();
        request.setUsername(user.getUsername());
        request.setStatus(0);
        service.updateUser(7L, request);
        checkSessions(false);
    }

    @Test
    void statusChangeOnlyRevokesOnCommit() {
        var request = new StatusUpdateRequest();
        request.setStatus(0);
        for (boolean commit : new boolean[]{false, true}) {
            TransactionSynchronizationManager.initSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(true);
            try {
                service.updateStatus(7L, request);
                checkSessions(true);
                if (commit) TransactionSynchronizationUtils.triggerAfterCommit();
                TransactionSynchronizationUtils.triggerAfterCompletion(commit
                        ? TransactionSynchronization.STATUS_COMMITTED : TransactionSynchronization.STATUS_ROLLED_BACK);
                checkSessions(!commit);
            } finally {
                TransactionSynchronizationManager.clear();
            }
        }
    }
}
