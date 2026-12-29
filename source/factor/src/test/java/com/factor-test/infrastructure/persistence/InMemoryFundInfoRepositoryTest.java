package com.factor.infrastructure.persistence;

import com.factor.domain.factor.FundInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 基金信息仓储内存实现测试
 */
class InMemoryFundInfoRepositoryTest {

    private InMemoryFundInfoRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryFundInfoRepository();
    }

    @Test
    void testFindByCodeExisting() {
        Optional<FundInfo> fund = repository.findByCode("000001");

        assertTrue(fund.isPresent());
        assertAll("existing fund 000001",
                () -> assertEquals("000001", fund.get().fundCode()),
                () -> assertEquals("易方达天天理财货币A", fund.get().fundName()),
                () -> assertEquals("天天理财A", fund.get().fundShortName()),
                () -> assertEquals("货币型", fund.get().fundType()),
                () -> assertEquals("易方达基金", fund.get().issuer()),
                () -> assertEquals("张经理", fund.get().fundManager()),
                () -> assertEquals("OPEN", fund.get().status()),
                () -> assertNotNull(fund.get().establishmentDate())
        );
    }

    @Test
    void testFindByCodeNotFound() {
        assertAll("not found cases",
                () -> assertFalse(repository.findByCode("999999").isPresent()),
                () -> assertFalse(repository.findByCode("").isPresent()),
                () -> assertFalse(repository.findByCode(null).isPresent())
        );
    }

    @Test
    void testFindAll() {
        List<FundInfo> funds = repository.findAll();

        assertNotNull(funds);
        assertTrue(funds.size() > 0);
    }

    @Test
    void testFindAllReturnsImmutableList() {
        List<FundInfo> funds = repository.findAll();

        assertThrows(UnsupportedOperationException.class, () ->
                funds.add(new FundInfo(
                        "999999", "测试基金", "测试", "货币型",
                        LocalDate.now(), "测试公司", "测试经理", "OPEN"
                )));
    }

    @Test
    void testDifferentFunds() {
        Optional<FundInfo> fund1 = repository.findByCode("000001");
        Optional<FundInfo> fund2 = repository.findByCode("110022");

        assertAll("different funds comparison",
                () -> assertTrue(fund1.isPresent()),
                () -> assertTrue(fund2.isPresent()),
                () -> assertEquals("易方达天天理财货币A", fund1.get().fundName()),
                () -> assertEquals("中欧医疗健康混合A", fund2.get().fundName()),
                () -> assertEquals("货币型", fund1.get().fundType()),
                () -> assertEquals("混合型", fund2.get().fundType()),
                () -> assertEquals("易方达基金", fund1.get().issuer()),
                () -> assertEquals("中欧基金", fund2.get().issuer()),
                () -> assertNotNull(fund1.get().establishmentDate()),
                () -> assertNotNull(fund2.get().establishmentDate())
        );
    }

    @Test
    void testAllFundsHaveRequiredFields() {
        List<FundInfo> funds = repository.findAll();

        assertFalse(funds.isEmpty());
        funds.forEach(fund -> {
            assertAll("required fields for " + fund.fundCode(),
                    () -> assertNotNull(fund.fundCode()),
                    () -> assertFalse(fund.fundCode().isEmpty()),
                    () -> assertNotNull(fund.fundName()),
                    () -> assertFalse(fund.fundName().isEmpty()),
                    () -> assertNotNull(fund.status()),
                    () -> assertFalse(fund.status().isEmpty())
            );
        });
    }
}
