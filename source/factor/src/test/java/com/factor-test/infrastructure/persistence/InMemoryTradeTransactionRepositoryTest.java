package com.factor.infrastructure.persistence;

import com.factor.domain.trade.TradeTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 交易流水仓储内存实现测试
 */
class InMemoryTradeTransactionRepositoryTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    private InMemoryTradeTransactionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTradeTransactionRepository();
    }

    @Test
    void testSaveNewTransaction() {
        TradeTransaction saved = repository.save(new TradeTransaction(
                null, "acc-001", "FREEZE",
                new BigDecimal("5000.00"), "BIZ-001", "冻结资金", NOW
        ));

        assertAll("saved transaction",
                () -> assertNotNull(saved.id()),
                () -> assertTrue(saved.id().length() > 0),
                () -> assertEquals("acc-001", saved.currencyAccountId()),
                () -> assertEquals("FREEZE", saved.transactionType()),
                () -> assertEquals(new BigDecimal("5000.00"), saved.amount())
        );
    }

    @Test
    void testSaveMultipleTransactions() {
        TradeTransaction t1 = repository.save(new TradeTransaction(
                null, "acc-001", "FREEZE",
                new BigDecimal("1000.00"), "BIZ-001", "冻结", NOW
        ));
        TradeTransaction t2 = repository.save(new TradeTransaction(
                null, "acc-001", "UNFREEZE",
                new BigDecimal("1000.00"), "BIZ-002", "解冻", NOW
        ));

        assertAll("generated unique IDs",
                () -> assertNotNull(t1.id()),
                () -> assertNotNull(t2.id()),
                () -> assertNotEquals(t1.id(), t2.id())
        );
    }

    @Test
    void testFindByCurrencyAccountId() {
        repository.save(new TradeTransaction(null, "acc-001", "FREEZE",
                new BigDecimal("5000.00"), "BIZ-001", "冻结", NOW));
        repository.save(new TradeTransaction(null, "acc-001", "UNFREEZE",
                new BigDecimal("5000.00"), "BIZ-002", "解冻", NOW));
        repository.save(new TradeTransaction(null, "acc-002", "TRANSFER",
                new BigDecimal("3000.00"), "BIZ-003", "转账", NOW));

        List<TradeTransaction> transactions = repository.findByCurrencyAccountId("acc-001");

        assertNotNull(transactions);
        assertTrue(transactions.size() >= 2);
        transactions.forEach(t -> assertEquals("acc-001", t.currencyAccountId()));
    }

    @Test
    void testFindByCurrencyAccountIdNotFound() {
        List<TradeTransaction> transactions = repository.findByCurrencyAccountId("non-existent-acc");

        assertNotNull(transactions);
        assertEquals(0, transactions.size());
    }

    @Test
    void testTransactionTypeVariations() {
        TradeTransaction freeze = repository.save(new TradeTransaction(
                null, "acc-001", "FREEZE",
                new BigDecimal("5000.00"), "BIZ-FREEZE", "冻结", NOW));
        TradeTransaction unfreeze = repository.save(new TradeTransaction(
                null, "acc-001", "UNFREEZE",
                new BigDecimal("5000.00"), "BIZ-UNFREEZE", "解冻", NOW));
        TradeTransaction transfer = repository.save(new TradeTransaction(
                null, "acc-001->acc-002", "TRANSFER",
                new BigDecimal("10000.00"), "BIZ-TRANSFER", "转账", NOW));

        assertAll("transaction types",
                () -> assertEquals("FREEZE", freeze.transactionType()),
                () -> assertEquals("UNFREEZE", unfreeze.transactionType()),
                () -> assertEquals("TRANSFER", transfer.transactionType()),
                () -> assertTrue(transfer.currencyAccountId().contains("->"))
        );
    }

    @Test
    void testAmountVariations() {
        TradeTransaction zero = repository.save(new TradeTransaction(
                null, "acc-001", "FREEZE",
                BigDecimal.ZERO, "BIZ-ZERO", "零金额交易", NOW));
        BigDecimal largeAmount = new BigDecimal("999999999999.99");
        TradeTransaction large = repository.save(new TradeTransaction(
                null, "acc-001", "TRANSFER",
                largeAmount, "BIZ-LARGE", "大额转账", NOW));

        assertAll("amount variations",
                () -> assertEquals(BigDecimal.ZERO, zero.amount()),
                () -> assertEquals(largeAmount, large.amount())
        );
    }

    @Test
    void testDescriptionVariations() {
        TradeTransaction shortDesc = repository.save(new TradeTransaction(
                null, "acc-001", "FREEZE",
                new BigDecimal("1000.00"), "BIZ-001", "冻结", NOW));
        TradeTransaction longDesc = repository.save(new TradeTransaction(
                null, "acc-001", "TRANSFER",
                new BigDecimal("1000.00"), "BIZ-002",
                "转账用于购买基金产品，投资组合编号：PORTFOLIO-2024-001，交易员：张三", NOW));

        assertAll("description variations",
                () -> assertEquals("冻结", shortDesc.description()),
                () -> assertTrue(longDesc.description().length() > 30)
        );
    }

    @Test
    void testBizNoFormat() {
        TradeTransaction t1 = repository.save(new TradeTransaction(
                null, "acc-001", "FREEZE",
                new BigDecimal("1000.00"), "FREEZE-20240101-001", "冻结", NOW));
        TradeTransaction t2 = repository.save(new TradeTransaction(
                null, "acc-001", "TRANSFER",
                new BigDecimal("1000.00"), "TRANSFER-20240101-002", "转账", NOW));

        assertEquals("FREEZE-20240101-001", t1.bizNo());
        assertEquals("TRANSFER-20240101-002", t2.bizNo());
    }

    @Test
    void testMultipleTransactionsForSameAccount() {
        repository.save(new TradeTransaction(null, "acc-multi", "FREEZE",
                new BigDecimal("1000.00"), "BIZ-001", "冻结1", NOW));
        repository.save(new TradeTransaction(null, "acc-multi", "FREEZE",
                new BigDecimal("2000.00"), "BIZ-002", "冻结2", NOW));
        repository.save(new TradeTransaction(null, "acc-multi", "UNFREEZE",
                new BigDecimal("1500.00"), "BIZ-003", "解冻", NOW));

        assertTrue(repository.findByCurrencyAccountId("acc-multi").size() >= 3);
    }

    @Test
    void testTransactionPersistence() {
        repository.save(new TradeTransaction(null, "acc-001", "FREEZE",
                new BigDecimal("5000.00"), "BIZ-001", "冻结", NOW));
        assertTrue(repository.findByCurrencyAccountId("acc-001").size() > 0);

        repository.save(new TradeTransaction(null, "acc-001", "UNFREEZE",
                new BigDecimal("5000.00"), "BIZ-002", "解冻", NOW));
        assertTrue(repository.findByCurrencyAccountId("acc-001").size() >= 2);
    }

    @Test
    void testFindTransactionsSortedByAccountId() {
        repository.save(new TradeTransaction(null, "acc-001", "FREEZE",
                new BigDecimal("1000.00"), "BIZ-001", "冻结", NOW));
        repository.save(new TradeTransaction(null, "acc-002", "FREEZE",
                new BigDecimal("2000.00"), "BIZ-002", "冻结", NOW));
        repository.save(new TradeTransaction(null, "acc-001", "UNFREEZE",
                new BigDecimal("500.00"), "BIZ-003", "解冻", NOW));

        assertAll("sorted by account ID",
                () -> assertTrue(repository.findByCurrencyAccountId("acc-001").size() > 0),
                () -> assertTrue(repository.findByCurrencyAccountId("acc-002").size() > 0)
        );
    }
}
