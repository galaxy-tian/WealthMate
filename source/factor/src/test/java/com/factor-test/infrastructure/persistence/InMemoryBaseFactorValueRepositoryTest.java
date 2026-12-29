package com.factor.infrastructure.persistence;

import com.factor.domain.factor.BaseFactorValue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 基础因子值仓储内存实现测试
 */
class InMemoryBaseFactorValueRepositoryTest {

    private InMemoryBaseFactorValueRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryBaseFactorValueRepository();
    }

    @Test
    void testQueryByFundAndFactor() {
        List<BaseFactorValue> values = repository.query("000001", "bf-1");

        assertNotNull(values);
        assertTrue(values.size() > 0);
        values.forEach(value -> {
            assertAll("value data integrity",
                    () -> assertEquals("000001", value.fundCode()),
                    () -> assertEquals("bf-1", value.baseFactorId()),
                    () -> assertNotNull(value.value()),
                    () -> assertTrue(value.value().compareTo(BigDecimal.ZERO) >= 0),
                    () -> assertNotNull(value.dataDate()),
                    () -> assertNotNull(value.updatedAt())
            );
        });
    }

    @Test
    void testQueryNotFound() {
        assertAll("not found cases",
                () -> assertEquals(0, repository.query("999999", "bf-999").size()),
                () -> assertEquals(0, repository.query("999999", "bf-1").size()),
                () -> assertEquals(0, repository.query("000001", "bf-999").size()),
                () -> assertEquals(0, repository.query("", "bf-1").size()),
                () -> assertEquals(0, repository.query("000001", "").size())
        );
    }

    @Test
    void testQueryMultipleDates() {
        List<BaseFactorValue> values = repository.query("000001", "bf-1");

        assertTrue(values.size() >= 3);
        assertAll("dates are populated",
                () -> assertNotNull(values.get(0).dataDate()),
                () -> assertNotNull(values.get(1).dataDate()),
                () -> assertNotNull(values.get(2).dataDate())
        );
    }

    @Test
    void testQueryReturnsImmutableList() {
        List<BaseFactorValue> values = repository.query("000001", "bf-1");

        assertThrows(UnsupportedOperationException.class, () ->
                values.add(new BaseFactorValue(
                        "test-id", "000001", "bf-1", LocalDate.now(),
                        BigDecimal.ONE, LocalDateTime.now()
                )));
    }

    @Test
    void testQueryMultipleValuesHaveDifferentValues() {
        List<BaseFactorValue> values = repository.query("000001", "bf-1");

        assertTrue(values.size() > 0);
        BigDecimal firstValue = values.get(0).value();
        boolean allSame = values.stream().allMatch(v -> v.value().equals(firstValue));
        assertFalse(allSame, "query results should contain different values");
    }
}
