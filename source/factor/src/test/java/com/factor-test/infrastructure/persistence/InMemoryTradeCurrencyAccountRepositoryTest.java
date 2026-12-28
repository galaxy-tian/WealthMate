package com.factor.infrastructure.persistence;

import com.factor.domain.trade.TradeCurrencyAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 交易银子账户仓储内存实现测试
 */
class InMemoryTradeCurrencyAccountRepositoryTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    private InMemoryTradeCurrencyAccountRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTradeCurrencyAccountRepository();
    }

    @Test
    void testFindAll() {
        assertTrue(repository.findAll().size() > 0);
    }

    @Test
    void testFindByIdExisting() {
        Optional<TradeCurrencyAccount> account = repository.findById("ca1");

        assertTrue(account.isPresent());
        assertAll("existing account ca1",
                () -> assertEquals("ca1", account.get().id()),
                () -> assertEquals("张三", account.get().customerName())
        );
    }

    @Test
    void testFindByIdNotFound() {
        assertFalse(repository.findById("non-existent-id").isPresent());
    }

    @Test
    void testFindByTraderId() {
        List<TradeCurrencyAccount> accounts = repository.findByTraderId("a2");

        assertNotNull(accounts);
        assertTrue(accounts.size() > 0);
        accounts.forEach(account -> assertEquals("a2", account.traderId()));
    }

    @Test
    void testFindByTraderIdNotFound() {
        List<TradeCurrencyAccount> accounts = repository.findByTraderId("non-existent-trader");

        assertNotNull(accounts);
        assertEquals(0, accounts.size());
    }

    @Test
    void testSaveNewAccount() {
        TradeCurrencyAccount saved = repository.save(new TradeCurrencyAccount(
                null, "trader-new", "customer-new", "王五",
                "CNY", new BigDecimal("50000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));

        assertAll("saved new account",
                () -> assertNotNull(saved.id()),
                () -> assertEquals("trader-new", saved.traderId()),
                () -> assertTrue(repository.findById(saved.id()).isPresent())
        );
    }

    @Test
    void testSaveExistingAccount() {
        TradeCurrencyAccount saved = repository.save(new TradeCurrencyAccount(
                "ca1", "a2", "c1001", "张三更新",
                "CNY", new BigDecimal("150000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));

        assertAll("saved existing account",
                () -> assertEquals("ca1", saved.id()),
                () -> assertEquals("张三更新", saved.customerName()),
                () -> assertEquals(new BigDecimal("150000.00"), saved.availableAmount())
        );
    }

    @Test
    void testSaveMultipleAccounts() {
        repository.save(new TradeCurrencyAccount(
                null, "trader-001", "customer-001", "用户1", "CNY",
                new BigDecimal("10000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));
        repository.save(new TradeCurrencyAccount(
                null, "trader-001", "customer-002", "用户2", "CNY",
                new BigDecimal("20000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));

        assertTrue(repository.findByTraderId("trader-001").size() >= 2);
    }

    @Test
    void testSaveWithFieldVariations() {
        TradeCurrencyAccount multiCurrency = repository.save(new TradeCurrencyAccount(
                null, "trader-multi", "customer-001", "多币种用户", "CNY",
                new BigDecimal("10000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));
        TradeCurrencyAccount usd = repository.save(new TradeCurrencyAccount(
                null, "trader-multi", "customer-001", "多币种用户", "USD",
                new BigDecimal("1000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));
        TradeCurrencyAccount frozen = repository.save(new TradeCurrencyAccount(
                null, "trader-frozen", "customer-frozen", "冻结用户", "CNY",
                new BigDecimal("80000.00"), new BigDecimal("20000.00"), "FROZEN", NOW, NOW
        ));
        TradeCurrencyAccount zeroBal = repository.save(new TradeCurrencyAccount(
                null, "trader-zero", "customer-zero", "零余额用户", "CNY",
                BigDecimal.ZERO, BigDecimal.ZERO, "OPEN", NOW, NOW
        ));

        assertAll("field variations",
                () -> assertNotNull(multiCurrency.id()),
                () -> assertNotEquals(multiCurrency.id(), usd.id()),
                () -> assertEquals(new BigDecimal("20000.00"), repository.findById(frozen.id()).get().frozenAmount()),
                () -> assertEquals("FROZEN", frozen.status()),
                () -> assertEquals(BigDecimal.ZERO, repository.findById(zeroBal.id()).get().availableAmount())
        );
    }

    @Test
    void testFindByIdAfterUpdate() {
        TradeCurrencyAccount original = repository.findById("ca1").orElseThrow();
        BigDecimal increased = original.availableAmount().add(new BigDecimal("10000.00"));

        repository.save(new TradeCurrencyAccount(
                "ca1", original.traderId(), original.customerId(), original.customerName(),
                original.currency(), increased, original.frozenAmount(),
                original.status(), original.createdAt(), NOW
        ));

        assertEquals(increased, repository.findById("ca1").get().availableAmount());
    }

    @Test
    void testFindByTraderIdWithMultipleResults() {
        repository.save(new TradeCurrencyAccount(
                null, "multi-trader", "customer-001", "客户1", "CNY",
                new BigDecimal("10000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));
        repository.save(new TradeCurrencyAccount(
                null, "multi-trader", "customer-002", "客户2", "CNY",
                new BigDecimal("20000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));
        repository.save(new TradeCurrencyAccount(
                null, "multi-trader", "customer-003", "客户3", "USD",
                new BigDecimal("5000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));

        assertTrue(repository.findByTraderId("multi-trader").size() >= 3);
    }

    @Test
    void testFindAllReturnsImmutableList() {
        assertThrows(UnsupportedOperationException.class, () ->
                repository.findAll().add(aTradeCurrencyAccount()));
    }

    @Test
    void testRepositoryPersistence() {
        TradeCurrencyAccount saved1 = repository.save(new TradeCurrencyAccount(
                null, "trader-persist", "customer-001", "持久化测试", "CNY",
                new BigDecimal("50000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));
        assertTrue(repository.findById(saved1.id()).isPresent());

        TradeCurrencyAccount saved2 = repository.save(new TradeCurrencyAccount(
                null, "trader-persist", "customer-002", "持久化测试2", "CNY",
                new BigDecimal("30000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW
        ));

        assertAll("persistence across operations",
                () -> assertTrue(repository.findById(saved1.id()).isPresent()),
                () -> assertTrue(repository.findById(saved2.id()).isPresent())
        );
    }
}
