package com.factor.infrastructure.persistence;

import com.factor.domain.factor.BaseFactor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 基础因子仓储内存实现测试
 */
class InMemoryBaseFactorRepositoryTest {

    private InMemoryBaseFactorRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryBaseFactorRepository();
    }

    @Test
    void testFindByIdExisting() {
        Optional<BaseFactor> factor = repository.findById("bf-1");

        assertTrue(factor.isPresent());
        assertAll("existing factor",
                () -> assertEquals("bf-1", factor.get().id()),
                () -> assertEquals("management_fee", factor.get().code()),
                () -> assertEquals("管理费率", factor.get().name())
        );
    }

    @Test
    void testFindByIdNotFound() {
        assertFalse(repository.findById("non-existent-id").isPresent());
    }

    @Test
    void testFindAll() {
        List<BaseFactor> factors = repository.findAll();

        assertNotNull(factors);
        assertTrue(factors.size() > 0);
    }

    @Test
    void testFindAllReturnsImmutable() {
        List<BaseFactor> factors = repository.findAll();

        assertThrows(UnsupportedOperationException.class,
                () -> factors.add(new BaseFactor(
                        "test-id", "test", "测试", "cat", "数值型", "元",
                        "日频", "Wind", "逻辑", true, true, "测试"
                )));
    }

    @Test
    void testSaveNewFactor() {
        BaseFactor saved = repository.save(new BaseFactor(
                null, "new_factor", "新因子", "cat-001", "数值型", "%",
                "日频", "Wind", "自定义逻辑", true, true, "新因子描述"
        ));

        assertNotNull(saved.id());
        assertEquals("new_factor", saved.code());

        assertTrue(repository.findById(saved.id()).isPresent(), "saved factor should be retrievable");
    }

    @Test
    void testSaveExistingFactor() {
        BaseFactor saved = repository.save(new BaseFactor(
                "bf-1", "management_fee", "管理费率更新", "cat-1-1",
                "数值型", "%", "月度", "Wind", "基金公告/费率表",
                true, true, "管理费率更新"
        ));

        assertEquals("bf-1", saved.id());
        assertEquals("管理费率更新", saved.name());
    }

    @Test
    void testSaveMultipleFactors() {
        repository.save(new BaseFactor(
                null, "factor1", "因子1", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑1", true, true, "描述1"
        ));
        repository.save(new BaseFactor(
                null, "factor2", "因子2", "cat-002", "数值型", "%",
                "月度", "Wind", "逻辑2", true, false, "描述2"
        ));

        List<BaseFactor> all = repository.findAll();
        assertTrue(all.size() >= 2, "should contain at least 2 factors after saving 2");
    }

    @Test
    void testFindByIdAfterUpdate() {
        repository.save(new BaseFactor(
                "bf-1", "management_fee", "管理费率修改", "cat-1-1",
                "数值型", "%", "月度", "Wind", "基金公告/费率表",
                true, true, "管理费率修改"
        ));

        Optional<BaseFactor> found = repository.findById("bf-1");
        assertTrue(found.isPresent());
        assertEquals("管理费率修改", found.get().name());
    }

    @Test
    void testSaveWithFieldVariations() {
        BaseFactor numeric = repository.save(new BaseFactor(
                null, "numeric", "数值因子", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", true, true, "数值因子"
        ));
        BaseFactor text = repository.save(new BaseFactor(
                null, "text", "文本因子", "cat-002", "文本型", null,
                "月度", "公告", "公告", true, false, "文本因子"
        ));
        BaseFactor disabled = repository.save(new BaseFactor(
                null, "disabled", "禁用因子", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", false, true, "禁用因子"
        ));
        BaseFactor nonDeriv = repository.save(new BaseFactor(
                null, "non_deriv", "不可衍生因子", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", true, false, "不可衍生"
        ));
        BaseFactor nullDesc = repository.save(new BaseFactor(
                null, "null_desc", "无描述因子", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", true, true, null
        ));

        assertAll("field variations",
                () -> assertEquals("数值型", numeric.dataType()),
                () -> assertEquals("文本型", text.dataType()),
                () -> assertFalse(disabled.enabled()),
                () -> assertFalse(nonDeriv.derivable()),
                () -> assertNull(nullDesc.description())
        );
    }

    @Test
    void testSaveWithUpdateFrequencyAndSourceVariations() {
        BaseFactor daily = repository.save(new BaseFactor(
                null, "daily", "日频因子", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", true, true, "日频因子"
        ));
        BaseFactor monthly = repository.save(new BaseFactor(
                null, "monthly", "月度因子", "cat-002", "数值型", "%",
                "月度", "Wind", "逻辑", true, true, "月度因子"
        ));
        BaseFactor wind = repository.save(new BaseFactor(
                null, "wind", "Wind因子", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", true, true, "Wind数据源"
        ));
        BaseFactor internal = repository.save(new BaseFactor(
                null, "internal", "内部因子", "cat-002", "数值型", "元",
                "日频", "内部系统", "计算", true, true, "内部数据源"
        ));

        assertAll("frequency and source",
                () -> assertEquals("日频", daily.updateFrequency()),
                () -> assertEquals("月度", monthly.updateFrequency()),
                () -> assertEquals("Wind", wind.dataSource()),
                () -> assertEquals("内部系统", internal.dataSource())
        );
    }

    @Test
    void testPersistenceAcrossOperations() {
        BaseFactor saved = repository.save(new BaseFactor(
                null, "persist1", "持久化1", "cat-001", "数值型", "元",
                "日频", "Wind", "逻辑", true, true, "持久化测试"
        ));

        assertTrue(repository.findById(saved.id()).isPresent(), "first save should persist");

        repository.save(new BaseFactor(
                null, "persist2", "持久化2", "cat-002", "数值型", "%",
                "月度", "Wind", "逻辑", true, true, "持久化测试2"
        ));

        assertTrue(repository.findById(saved.id()).isPresent(), "first entity should persist after second save");
    }
}
