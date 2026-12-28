package com.factor.domain.factor;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.factor.testutil.TestDataFactory.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 基金信息领域模型测试
 */
class FundInfoTest {

    private static final LocalDate EST_DATE = LocalDate.of(2020, 1, 1);

    @Test
    void testCreateFundInfo() {
        FundInfo fundInfo = new FundInfo(
                "000001", "易方达天天理财货币A", "天天理财A", "货币型",
                EST_DATE, "易方达基金", "张经理", "OPEN"
        );

        assertAll("constructor",
                () -> assertEquals("000001", fundInfo.fundCode()),
                () -> assertEquals("易方达天天理财货币A", fundInfo.fundName()),
                () -> assertEquals("天天理财A", fundInfo.fundShortName()),
                () -> assertEquals("货币型", fundInfo.fundType()),
                () -> assertEquals(EST_DATE, fundInfo.establishmentDate()),
                () -> assertEquals("易方达基金", fundInfo.issuer()),
                () -> assertEquals("张经理", fundInfo.fundManager()),
                () -> assertEquals("OPEN", fundInfo.status())
        );
    }

    @Test
    void testFieldVariations() {
        assertAll("fund types",
                () -> assertEquals("货币型", withType("货币型").fundType()),
                () -> assertEquals("混合型", withType("混合型").fundType()),
                () -> assertEquals("股票型", withType("股票型").fundType())
        );

        assertAll("statuses",
                () -> assertEquals("OPEN", withStatus("OPEN").status()),
                () -> assertEquals("CLOSED", withStatus("CLOSED").status())
        );

        assertAll("short name",
                () -> assertEquals("天天理财A", withShortName("天天理财A").fundShortName()),
                () -> assertTrue(withFullName().fundName().length() > withFullName().fundShortName().length())
        );

        assertAll("establishment dates",
                () -> assertEquals(LocalDate.of(2010, 1, 1), withEstDate(LocalDate.of(2010, 1, 1)).establishmentDate()),
                () -> assertEquals(LocalDate.of(2020, 6, 15), withEstDate(LocalDate.of(2020, 6, 15)).establishmentDate())
        );

        assertAll("issuers",
                () -> assertEquals("易方达基金", withIssuer("易方达基金").issuer()),
                () -> assertEquals("中欧基金", withIssuer("中欧基金").issuer())
        );

        assertAll("managers",
                () -> assertEquals("张经理", withManager("张经理").fundManager()),
                () -> assertEquals("李经理", withManager("李经理").fundManager())
        );

        assertAll("fund codes",
                () -> assertEquals("000001", withCode("000001").fundCode()),
                () -> assertEquals("110022", withCode("110022").fundCode())
        );
    }

    @Test
    void testEquality() {
        FundInfo f1 = new FundInfo(
                "000001", "易方达天天理财货币A", "天天理财A", "货币型",
                EST_DATE, "易方达基金", "张经理", "OPEN"
        );
        FundInfo f2 = new FundInfo(
                "000001", "易方达天天理财货币A", "天天理财A", "货币型",
                EST_DATE, "易方达基金", "张经理", "OPEN"
        );

        assertEquals(f1, f2);
        assertEquals(f1.hashCode(), f2.hashCode());
    }

    @Test
    void testToString() {
        FundInfo fundInfo = new FundInfo(
                "000001", "易方达天天理财货币A", "天天理财A", "货币型",
                EST_DATE, "易方达基金", "张经理", "OPEN"
        );

        String str = fundInfo.toString();
        assertAll("toString",
                () -> assertTrue(str.contains("000001")),
                () -> assertTrue(str.contains("易方达天天理财货币A"))
        );
    }

    private static FundInfo withType(String type) {
        return new FundInfo("000001", "基金", "基金", type, EST_DATE, "公司", "经理", "OPEN");
    }

    private static FundInfo withStatus(String status) {
        return new FundInfo("000001", "基金", "基金", "货币型", EST_DATE, "公司", "经理", status);
    }

    private static FundInfo withShortName(String shortName) {
        return new FundInfo("000001", "易方达天天理财货币市场基金A类", shortName, "货币型",
                EST_DATE, "易方达基金", "张经理", "OPEN");
    }

    private static FundInfo withFullName() {
        return new FundInfo("000001", "易方达天天理财货币市场基金A类", "天天理财A",
                "货币型", EST_DATE, "易方达基金", "张经理", "OPEN");
    }

    private static FundInfo withEstDate(LocalDate date) {
        return new FundInfo("000001", "基金", "基金", "货币型", date, "公司", "经理", "OPEN");
    }

    private static FundInfo withIssuer(String issuer) {
        return new FundInfo("000001", "基金", "基金", "货币型", EST_DATE, issuer, "经理", "OPEN");
    }

    private static FundInfo withManager(String manager) {
        return new FundInfo("000001", "基金", "基金", "货币型", EST_DATE, "公司", manager, "OPEN");
    }

    private static FundInfo withCode(String code) {
        return new FundInfo(code, "基金", "基金", "货币型", EST_DATE, "公司", "经理", "OPEN");
    }
}
