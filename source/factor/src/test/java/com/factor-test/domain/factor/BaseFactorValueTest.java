package com.factor.domain.factor;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 基础因子值领域模型测试
 */
class BaseFactorValueTest {

    @Test
    void testCreateBaseFactorValue() {
        BaseFactorValue value = aBaseFactorValue();

        assertEquals("bfv-001", value.id());
        assertEquals("000001", value.fundCode());
        assertEquals("bf-001", value.baseFactorId());
        assertNotNull(value.dataDate());
        assertEquals(new BigDecimal("1.2345"), value.value());
        assertNotNull(value.updatedAt());
    }

    @Test
    void testNullId() {
        BaseFactorValue value = new BaseFactorValue(
                null, "000001", "bf-001", LocalDate.now(),
                new BigDecimal("1.2345"), LocalDateTime.now()
        );

        assertNull(value.id());
        assertEquals("000001", value.fundCode());
        assertEquals("bf-001", value.baseFactorId());
    }

    @Test
    void testFieldVariations() {
        LocalDate d1 = LocalDate.of(2024, 1, 1);
        LocalDate d2 = LocalDate.of(2024, 1, 2);

        assertAll("fund code variation",
                () -> assertEquals("000001", withFund("000001").fundCode()),
                () -> assertEquals("000002", withFund("000002").fundCode())
        );

        assertAll("factor ID variation",
                () -> assertEquals("bf-001", withFactor("bf-001").baseFactorId()),
                () -> assertEquals("bf-002", withFactor("bf-002").baseFactorId())
        );

        assertAll("date variation",
                () -> assertEquals(d1, withDate(d1).dataDate()),
                () -> assertEquals(d2, withDate(d2).dataDate())
        );

        assertAll("value variations",
                () -> assertEquals(BigDecimal.ZERO, withValue(BigDecimal.ZERO).value()),
                () -> assertEquals(new BigDecimal("-0.0150"), withValue(new BigDecimal("-0.0150")).value()),
                () -> assertEquals(new BigDecimal("999999.9999"), withValue(new BigDecimal("999999.9999")).value()),
                () -> assertEquals(new BigDecimal("0.123456789"), withValue(new BigDecimal("0.123456789")).value())
        );
    }

    @Test
    void testEquality() {
        BaseFactorValue v1 = aBaseFactorValue();
        BaseFactorValue v2 = aBaseFactorValue();

        assertEquals(v1, v2);
        assertEquals(v1.hashCode(), v2.hashCode());
    }

    @Test
    void testToString() {
        String str = aBaseFactorValue().toString();

        assertAll("toString",
                () -> assertTrue(str.contains("bfv-001")),
                () -> assertTrue(str.contains("000001"))
        );
    }

    private static BaseFactorValue withFund(String fundCode) {
        return new BaseFactorValue("bfv-001", fundCode, "bf-001",
                LocalDate.now(), new BigDecimal("1.2345"), LocalDateTime.now());
    }

    private static BaseFactorValue withFactor(String factorId) {
        return new BaseFactorValue("bfv-001", "000001", factorId,
                LocalDate.now(), new BigDecimal("1.2345"), LocalDateTime.now());
    }

    private static BaseFactorValue withDate(LocalDate date) {
        return new BaseFactorValue("bfv-001", "000001", "bf-001",
                date, new BigDecimal("1.2345"), LocalDateTime.now());
    }

    private static BaseFactorValue withValue(BigDecimal value) {
        return new BaseFactorValue("bfv-001", "000001", "bf-001",
                LocalDate.now(), value, LocalDateTime.now());
    }
}
