package com.factor.domain.trade;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 交易银子账户领域模型测试
 */
class TradeCurrencyAccountTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    @Test
    void testCreateTradeCurrencyAccount() {
        TradeCurrencyAccount account = aTradeCurrencyAccount();

        assertEquals("acc-001", account.id());
        assertEquals("trader-001", account.traderId());
        assertEquals("customer-001", account.customerId());
        assertEquals("张三", account.customerName());
        assertEquals("CNY", account.currency());
        assertEquals(new BigDecimal("10000.00"), account.availableAmount());
        assertEquals(BigDecimal.ZERO, account.frozenAmount());
        assertEquals("OPEN", account.status());
        assertNotNull(account.createdAt());
        assertNotNull(account.updatedAt());
    }

    @Test
    void testNullId() {
        TradeCurrencyAccount account = new TradeCurrencyAccount(
                null, "trader-001", "customer-001", "李四",
                "CNY", BigDecimal.ZERO, BigDecimal.ZERO, "OPEN", NOW, NOW
        );

        assertNull(account.id());
        assertEquals("trader-001", account.traderId());
    }

    @Test
    void testFieldVariations() {
        assertAll("currency",
                () -> assertEquals("CNY", withCurrency("CNY").currency()),
                () -> assertEquals("USD", withCurrency("USD").currency())
        );

        assertAll("status",
                () -> assertEquals("OPEN", withStatus("OPEN").status()),
                () -> assertEquals("FROZEN", withStatus("FROZEN").status())
        );

        assertAll("amounts",
                () -> assertEquals(new BigDecimal("80000.00"), withAmounts("80000.00", "20000.00").availableAmount()),
                () -> assertEquals(new BigDecimal("20000.00"), withAmounts("80000.00", "20000.00").frozenAmount()),
                () -> assertEquals(BigDecimal.ZERO, withAmounts("0", "0").availableAmount()),
                () -> assertEquals(new BigDecimal("999999999999.99"), withAmounts("999999999999.99", "0").availableAmount())
        );
    }

    @Test
    void testEquality() {
        TradeCurrencyAccount a1 = aTradeCurrencyAccount();
        TradeCurrencyAccount a2 = aTradeCurrencyAccount();

        assertEquals(a1, a2);
        assertEquals(a1.hashCode(), a2.hashCode());
    }

    @Test
    void testToString() {
        String str = aTradeCurrencyAccount().toString();

        assertAll("toString",
                () -> assertTrue(str.contains("acc-001")),
                () -> assertTrue(str.contains("张三")),
                () -> assertTrue(str.contains("CNY"))
        );
    }

    private static TradeCurrencyAccount withCurrency(String currency) {
        return new TradeCurrencyAccount("acc-001", "trader-001", "customer-001", "张三",
                currency, new BigDecimal("10000.00"), BigDecimal.ZERO, "OPEN", NOW, NOW);
    }

    private static TradeCurrencyAccount withStatus(String status) {
        return new TradeCurrencyAccount("acc-001", "trader-001", "customer-001", "张三",
                "CNY", new BigDecimal("10000.00"), BigDecimal.ZERO, status, NOW, NOW);
    }

    private static TradeCurrencyAccount withAmounts(String available, String frozen) {
        return new TradeCurrencyAccount("acc-001", "trader-001", "customer-001", "张三",
                "CNY", new BigDecimal(available), new BigDecimal(frozen), "OPEN", NOW, NOW);
    }
}
