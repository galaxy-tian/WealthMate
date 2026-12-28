package com.factor.domain.factor;

import org.junit.jupiter.api.Test;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 基础因子领域模型测试
 */
class BaseFactorTest {

    @Test
    void testCreateBaseFactor() {
        BaseFactor factor = aBaseFactor();

        assertEquals("bf-001", factor.id());
        assertEquals("nav", factor.code());
        assertEquals("单位净值", factor.name());
        assertEquals("cat-001", factor.categoryId());
        assertEquals("数值型", factor.dataType());
        assertEquals("元", factor.unit());
        assertEquals("日频", factor.updateFrequency());
        assertEquals("Wind", factor.dataSource());
        assertTrue(factor.enabled());
        assertTrue(factor.derivable());
    }

    @Test
    void testNullFields() {
        BaseFactor nullId = new BaseFactor(
                null, "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", true, true, "单位净值因子"
        );
        assertNull(nullId.id());

        BaseFactor nullUnit = new BaseFactor(
                "bf-001", "fund_name", "基金名称", "cat-002", "文本型", null,
                "月度", "公告", "基金公告", true, false, "文本因子"
        );
        assertNull(nullUnit.unit());

        BaseFactor nullDesc = new BaseFactor(
                "bf-001", "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", true, true, null
        );
        assertNull(nullDesc.description());
    }

    @Test
    void testToggleableStates() {
        assertAll("enabled state",
                () -> assertTrue(aBaseFactor("bf-001", "nav", "单位净值").enabled()),
                () -> assertFalse(withDisabled().enabled())
        );

        assertAll("derivable state",
                () -> assertTrue(aBaseFactor("bf-001", "nav", "单位净值").derivable()),
                () -> assertFalse(withNonDerivable().derivable())
        );
    }

    @Test
    void testDataTypeVariations() {
        BaseFactor numeric = new BaseFactor(
                "bf-001", "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", true, true, "数值因子"
        );
        BaseFactor text = new BaseFactor(
                "bf-002", "fund_name", "基金名称", "cat-002", "文本型", null,
                "月度", "公告", "基金公告", true, false, "文本因子"
        );

        assertEquals("数值型", numeric.dataType());
        assertEquals("文本型", text.dataType());
    }

    @Test
    void testUpdateFrequencyVariations() {
        BaseFactor daily = new BaseFactor(
                "bf-001", "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", true, true, "日频因子"
        );
        BaseFactor monthly = new BaseFactor(
                "bf-002", "management_fee", "管理费率", "cat-001", "数值型", "%",
                "月度", "Wind", "基金公告", true, true, "月度因子"
        );

        assertEquals("日频", daily.updateFrequency());
        assertEquals("月度", monthly.updateFrequency());
    }

    @Test
    void testDataSourceVariations() {
        BaseFactor wind = new BaseFactor(
                "bf-001", "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", true, true, "Wind数据"
        );
        BaseFactor internal = new BaseFactor(
                "bf-002", "custom_factor", "自定义因子", "cat-003", "数值型", "%",
                "日频", "内部系统", "计算公式", true, true, "内部数据"
        );

        assertEquals("Wind", wind.dataSource());
        assertEquals("内部系统", internal.dataSource());
    }

    @Test
    void testEquality() {
        BaseFactor f1 = aBaseFactor();
        BaseFactor f2 = aBaseFactor();

        assertEquals(f1, f2);
        assertEquals(f1.hashCode(), f2.hashCode());
    }

    @Test
    void testToString() {
        String str = aBaseFactor().toString();

        assertAll("toString",
                () -> assertTrue(str.contains("bf-001")),
                () -> assertTrue(str.contains("nav")),
                () -> assertTrue(str.contains("单位净值"))
        );
    }

    private static BaseFactor withDisabled() {
        return new BaseFactor(
                "bf-002", "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", false, true, "单位净值因子"
        );
    }

    private static BaseFactor withNonDerivable() {
        return new BaseFactor(
                "bf-002", "nav", "单位净值", "cat-001", "数值型", "元",
                "日频", "Wind", "每日净值", true, false, "单位净值因子"
        );
    }
}
