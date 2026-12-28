package com.factor.domain.factor;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 衍生因子领域模型测试
 */
class DerivativeFactorTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    @Test
    void testConstructorAndGetters() {
        DerivedFactor factor = new DerivedFactor(
                "df-001", "市盈率", "formula-001", new java.math.BigDecimal("15.5"),
                "倍", "ACTIVE", NOW, NOW.plusHours(1)
        );

        assertAll("constructor",
                () -> assertEquals("df-001", factor.id()),
                () -> assertEquals("市盈率", factor.name()),
                () -> assertEquals("formula-001", factor.formulaId()),
                () -> assertEquals(new java.math.BigDecimal("15.5"), factor.value()),
                () -> assertEquals("倍", factor.unit()),
                () -> assertEquals("ACTIVE", factor.status()),
                () -> assertEquals(NOW, factor.createdAt()),
                () -> assertEquals(NOW.plusHours(1), factor.updatedAt())
        );
    }

    @Test
    void testNullValues() {
        DerivedFactor factor = new DerivedFactor(
                null, null, null, null, null, null, null, null
        );

        assertAll("all null fields",
                () -> assertNull(factor.id()),
                () -> assertNull(factor.name()),
                () -> assertNull(factor.formulaId()),
                () -> assertNull(factor.value()),
                () -> assertNull(factor.unit()),
                () -> assertNull(factor.status()),
                () -> assertNull(factor.createdAt()),
                () -> assertNull(factor.updatedAt())
        );
    }

    @Test
    void testEquality() {
        DerivedFactor f1 = new DerivedFactor(
                "df-001", "市盈率", "formula-001", new java.math.BigDecimal("15.5"),
                "倍", "ACTIVE", NOW, NOW
        );
        DerivedFactor f2 = new DerivedFactor(
                "df-001", "市盈率", "formula-001", new java.math.BigDecimal("15.5"),
                "倍", "ACTIVE", NOW, NOW
        );

        assertEquals(f1, f2);
        assertEquals(f1.hashCode(), f2.hashCode());
    }

    @Test
    void testInequality() {
        DerivedFactor f1 = new DerivedFactor(
                "df-001", "市盈率", "formula-001", new java.math.BigDecimal("15.5"),
                "倍", "ACTIVE", NOW, NOW
        );
        DerivedFactor f2 = new DerivedFactor(
                "df-002", "市净率", "formula-002", new java.math.BigDecimal("2.3"),
                "倍", "ACTIVE", NOW, NOW
        );

        assertNotEquals(f1, f2);
    }

    @Test
    void testToString() {
        DerivedFactor factor = new DerivedFactor(
                "df-001", "市盈率", "formula-001", new java.math.BigDecimal("15.5"),
                "倍", "ACTIVE", NOW, NOW
        );

        String str = factor.toString();
        assertAll("toString",
                () -> assertTrue(str.contains("df-001")),
                () -> assertTrue(str.contains("市盈率")),
                () -> assertTrue(str.contains("15.5"))
        );
    }
}
