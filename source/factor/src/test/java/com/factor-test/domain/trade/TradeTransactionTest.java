package com.factor.domain.trade;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 交易流水领域模型测试
 */
class TradeTransactionTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    @Test
    void testCreateTradeTransaction() {
        TradeTransaction txn = aTradeTransaction();

        assertEquals("txn-001", txn.id());
        assertEquals("acc-001", txn.currencyAccountId());
        assertEquals("FREEZE", txn.transactionType());
        assertEquals(new BigDecimal("5000.00"), txn.amount());
        assertEquals("BIZ-20240101-001", txn.bizNo());
        assertEquals("冻结资金用于投资", txn.description());
        assertNotNull(txn.occurredAt());
    }

    @Test
    void testNullId() {
        TradeTransaction txn = new TradeTransaction(
                null, "acc-001", "FREEZE",
                new BigDecimal("5000.00"), "BIZ-001", "冻结资金", NOW
        );

        assertNull(txn.id());
        assertEquals("acc-001", txn.currencyAccountId());
        assertEquals("FREEZE", txn.transactionType());
    }

    @Test
    void testTransactionTypes() {
        assertAll("types",
                () -> assertEquals("FREEZE", withType("FREEZE").transactionType()),
                () -> assertEquals("UNFREEZE", withType("UNFREEZE").transactionType()),
                () -> assertEquals("TRANSFER", withType("TRANSFER").transactionType())
        );
    }

    @Test
    void testAmountVariations() {
        assertAll("amounts",
                () -> assertEquals(BigDecimal.ZERO, withAmount(BigDecimal.ZERO).amount()),
                () -> assertEquals(new BigDecimal("999999999999.99"), withAmount(new BigDecimal("999999999999.99")).amount())
        );
    }

    @Test
    void testDescriptionVariations() {
        TradeTransaction shortDesc = new TradeTransaction(
                "txn-001", "acc-001", "FREEZE",
                new BigDecimal("1000.00"), "BIZ-001", "冻结", NOW
        );
        TradeTransaction longDesc = new TradeTransaction(
                "txn-002", "acc-001", "TRANSFER",
                new BigDecimal("1000.00"), "BIZ-002",
                "转账用于购买基金产品，投资组合编号：PORTFOLIO-2024-001", NOW
        );

        assertEquals("冻结", shortDesc.description());
        assertTrue(longDesc.description().length() > 20);
    }

    @Test
    void testTransferCurrencyAccountId() {
        TradeTransaction txn = new TradeTransaction(
                "txn-001", "acc-001->acc-002", "TRANSFER",
                new BigDecimal("10000.00"), "BIZ-001", "账户间转账", NOW
        );

        assertEquals("acc-001->acc-002", txn.currencyAccountId());
        assertTrue(txn.currencyAccountId().contains("->"));
    }

    @Test
    void testBizNoFormat() {
        TradeTransaction freeze = new TradeTransaction(
                "txn-001", "acc-001", "FREEZE",
                new BigDecimal("1000.00"), "FREEZE-20240101-001", "冻结", NOW
        );
        TradeTransaction transfer = new TradeTransaction(
                "txn-002", "acc-001", "TRANSFER",
                new BigDecimal("1000.00"), "TRANSFER-20240101-002", "转账", NOW
        );

        assertTrue(freeze.bizNo().startsWith("FREEZE"));
        assertTrue(transfer.bizNo().startsWith("TRANSFER"));
    }

    @Test
    void testEquality() {
        TradeTransaction t1 = aTradeTransaction();
        TradeTransaction t2 = aTradeTransaction();

        assertEquals(t1, t2);
        assertEquals(t1.hashCode(), t2.hashCode());
    }

    @Test
    void testToString() {
        String str = aTradeTransaction().toString();

        assertAll("toString",
                () -> assertTrue(str.contains("txn-001")),
                () -> assertTrue(str.contains("FREEZE")),
                () -> assertTrue(str.contains("5000.00"))
        );
    }

    private static TradeTransaction withType(String type) {
        return new TradeTransaction("txn-001", "acc-001", type,
                new BigDecimal("5000.00"), "BIZ-001", "测试", NOW);
    }

    private static TradeTransaction withAmount(BigDecimal amount) {
        return new TradeTransaction("txn-001", "acc-001", "FREEZE",
                amount, "BIZ-001", "测试", NOW);
    }
}
