package com.factor.application.auth;

import com.factor.common.exception.BusinessException;
import com.factor.domain.auth.Account;
import com.factor.domain.auth.AuthSession;
import com.factor.domain.auth.Role;
import com.factor.domain.auth.UserType;
import com.factor.domain.auth.repository.AccountRepository;
import com.factor.domain.auth.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private RoleRepository roleRepository;

    @InjectMocks
    private AuthApplicationServiceImpl authService;

    private Account mockAccount;
    private Role mockRole;

    @BeforeEach
    void setUp() {
        mockAccount = aTraderAccount();
        mockRole = aTraderRole();
    }

    // ==================== login 方法测试 ====================

    @Test
    void login_shouldSucceed_whenCredentialsAreCorrect() {
        when(accountRepository.findByUsername("testuser")).thenReturn(Optional.of(mockAccount));
        when(roleRepository.findById("role1")).thenReturn(Optional.of(mockRole));

        AuthSession session = authService.login("testuser", "password123", "TRADER");

        assertAll("successful login",
                () -> assertNotNull(session),
                () -> assertEquals("token-testuser-TRADER", session.token()),
                () -> assertEquals(mockAccount, session.account()),
                () -> assertEquals(mockRole, session.role()),
                () -> assertFalse(session.menus().isEmpty())
        );
    }

    @Test
    void login_shouldThrowException_whenUsernameNotFound() {
        when(accountRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("unknown", "password123", "TRADER"));

        assertNotNull(ex.getMessage());
    }

    @Test
    void login_shouldThrowException_whenUserTypeMismatch() {
        Account customer = aCustomerAccount();
        when(accountRepository.findByUsername("customer")).thenReturn(Optional.of(customer));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("customer", "customer123", "TRADER"));

        assertNotNull(ex.getMessage());
    }

    @Test
    void login_shouldThrowException_whenAccountDisabled() {
        Account disabled = new Account(
                "1", "testuser", "password123", "测试用户",
                UserType.TRADER, "role1", "tenant1", false
        );
        when(accountRepository.findByUsername("testuser")).thenReturn(Optional.of(disabled));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("testuser", "password123", "TRADER"));

        assertNotNull(ex.getMessage());
    }

    @Test
    void login_shouldThrowException_whenPasswordWrong() {
        when(accountRepository.findByUsername("testuser")).thenReturn(Optional.of(mockAccount));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("testuser", "wrongpassword", "TRADER"));

        assertNotNull(ex.getMessage());
    }

    @Test
    void login_shouldThrowException_whenRoleNotFound() {
        when(accountRepository.findByUsername("testuser")).thenReturn(Optional.of(mockAccount));
        when(roleRepository.findById("role1")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("testuser", "password123", "TRADER"));

        assertNotNull(ex.getMessage());
    }

    // ==================== buildMenus 权限菜单测试 ====================

    @Test
    void login_shouldReturnAdminMenus_whenUserIsSystemAdmin() {
        Account adminAccount = anAdminAccount();
        Role adminRole = anAdminRole();

        when(accountRepository.findByUsername("admin")).thenReturn(Optional.of(adminAccount));
        when(roleRepository.findById("role2")).thenReturn(Optional.of(adminRole));

        AuthSession session = authService.login("admin", "admin123", "SYSTEM_ADMIN");

        assertNotNull(session);
        assertEquals(10, session.menus().size());
    }

    @Test
    void login_shouldReturnTraderMenus_whenUserIsTrader() {
        when(accountRepository.findByUsername("testuser")).thenReturn(Optional.of(mockAccount));
        when(roleRepository.findById("role1")).thenReturn(Optional.of(mockRole));

        AuthSession session = authService.login("testuser", "password123", "TRADER");

        assertNotNull(session);
        assertEquals(4, session.menus().size());
    }

    @Test
    void login_shouldReturnCustomerMenus_whenUserIsCustomer() {
        Account customerAccount = aCustomerAccount();
        Role customerRole = aCustomerRole();

        when(accountRepository.findByUsername("customer")).thenReturn(Optional.of(customerAccount));
        when(roleRepository.findById("role3")).thenReturn(Optional.of(customerRole));

        AuthSession session = authService.login("customer", "customer123", "CUSTOMER");

        assertNotNull(session);
        assertEquals(8, session.menus().size());
    }
}
