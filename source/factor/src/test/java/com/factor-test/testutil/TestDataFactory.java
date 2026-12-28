package com.factor.testutil;

import com.factor.domain.auth.Account;
import com.factor.domain.auth.AuthSession;
import com.factor.domain.auth.PermissionCode;
import com.factor.domain.auth.Role;
import com.factor.domain.auth.RoleScope;
import com.factor.domain.auth.UserType;
import com.factor.domain.factor.BaseFactor;
import com.factor.domain.factor.BaseFactorValue;
import com.factor.domain.factor.DerivativeFactor;
import com.factor.domain.factor.DerivativeFactorValue;
import com.factor.domain.factor.FactorCategoryNode;
import com.factor.domain.factor.FundInfo;
import com.factor.domain.factor.StyleFactorDefinition;
import com.factor.domain.factor.StyleFactorValue;
import com.factor.domain.trade.TradeCurrencyAccount;
import com.factor.domain.trade.TradeTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 测试数据工厂 —— 提供领域模型对象的便捷创建方法，
 * 消除测试中大量的构造函数参数重复。
 */
public final class TestDataFactory {

    private TestDataFactory() {}

    // ==================== BaseFactor ====================

    public static final String DEFAULT_BF_ID = "bf-001";
    public static final String DEFAULT_BF_CODE = "nav";
    public static final String DEFAULT_BF_NAME = "单位净值";
    public static final String DEFAULT_BF_CATEGORY = "cat-001";
    public static final String DEFAULT_BF_DATA_TYPE = "数值型";
    public static final String DEFAULT_BF_UNIT = "元";
    public static final String DEFAULT_BF_FREQUENCY = "日频";
    public static final String DEFAULT_BF_SOURCE = "Wind";

    public static BaseFactor aBaseFactor() {
        return new BaseFactor(
                DEFAULT_BF_ID, DEFAULT_BF_CODE, DEFAULT_BF_NAME, DEFAULT_BF_CATEGORY,
                DEFAULT_BF_DATA_TYPE, DEFAULT_BF_UNIT, DEFAULT_BF_FREQUENCY, DEFAULT_BF_SOURCE,
                "每日净值", true, true, "单位净值因子"
        );
    }

    public static BaseFactor aBaseFactor(String id, String code, String name) {
        return new BaseFactor(
                id, code, name, DEFAULT_BF_CATEGORY,
                DEFAULT_BF_DATA_TYPE, DEFAULT_BF_UNIT, DEFAULT_BF_FREQUENCY, DEFAULT_BF_SOURCE,
                "每日净值", true, true, name + "描述"
        );
    }

    // ==================== BaseFactorValue ====================

    public static final String DEFAULT_BFV_ID = "bfv-001";
    public static final String DEFAULT_FUND_CODE = "000001";
    public static final String DEFAULT_BF_ID_REF = "bf-001";

    public static BaseFactorValue aBaseFactorValue() {
        return aBaseFactorValue(new BigDecimal("1.2345"));
    }

    public static BaseFactorValue aBaseFactorValue(BigDecimal value) {
        return new BaseFactorValue(
                DEFAULT_BFV_ID, DEFAULT_FUND_CODE, DEFAULT_BF_ID_REF,
                LocalDate.now(), value, LocalDateTime.now()
        );
    }

    // ==================== DerivativeFactor ====================

    public static final String DEFAULT_DF_ID = "d1";

    public static DerivativeFactor aDerivativeFactor() {
        return new DerivativeFactor(
                DEFAULT_DF_ID, "derived_roe", "衍生ROE", "admin",
                LocalDateTime.now(), "公式: ROE * 1.2", "ROE * 1.2", true, "cat-5"
        );
    }

    public static DerivativeFactor aDerivativeFactor(String id, String name) {
        return new DerivativeFactor(
                id, "code_" + id, name, "admin",
                LocalDateTime.now(), "公式: " + name, name + "*1.0", true, "cat-5"
        );
    }

    // ==================== DerivativeFactorValue ====================

    public static DerivativeFactorValue aDerivativeFactorValue() {
        return new DerivativeFactorValue(
                DEFAULT_FUND_CODE, DEFAULT_DF_ID, "daily",
                LocalDate.now(), BigDecimal.valueOf(12.0), LocalDateTime.now()
        );
    }

    // ==================== FundInfo ====================

    public static final String DEFAULT_FI_CODE = "000001";

    public static FundInfo aFundInfo() {
        return new FundInfo(
                DEFAULT_FI_CODE, "华夏成长", "华夏成长", "股票型",
                LocalDate.now(), "华夏基金", "张经理", "OPEN"
        );
    }

    // ==================== StyleFactorDefinition ====================

    public static final String DEFAULT_SF_ID = "s1";

    public static StyleFactorDefinition aStyleFactorDef() {
        return new StyleFactorDefinition(
                DEFAULT_SF_ID, "成长风格", "admin",
                LocalDateTime.now(), "成长风格因子", true, "cat-5"
        );
    }

    // ==================== StyleFactorValue ====================

    public static StyleFactorValue aStyleFactorValue() {
        return new StyleFactorValue(
                DEFAULT_FUND_CODE, DEFAULT_SF_ID, "daily",
                LocalDate.now(), BigDecimal.valueOf(20.0), LocalDateTime.now()
        );
    }

    // ==================== FactorCategoryNode ====================

    public static FactorCategoryNode aCategoryNode() {
        return new FactorCategoryNode("c1", "收益类", null, 1, 0, null, false, null);
    }

    // ==================== Account ====================

    public static final String DEFAULT_ACCOUNT_ID = "1";

    public static Account aTraderAccount() {
        return new Account(
                DEFAULT_ACCOUNT_ID, "testuser", "password123", "测试用户",
                UserType.TRADER, "role1", "tenant1", true
        );
    }

    public static Account anAdminAccount() {
        return new Account(
                "2", "admin", "admin123", "管理员",
                UserType.SYSTEM_ADMIN, "role2", "tenant1", true
        );
    }

    public static Account aCustomerAccount() {
        return new Account(
                "3", "customer", "customer123", "客户",
                UserType.CUSTOMER, "role3", "tenant1", true
        );
    }

    // ==================== Role ====================

    public static final String DEFAULT_ROLE_ID = "role1";

    public static Role aTraderRole() {
        return new Role(
                DEFAULT_ROLE_ID, "TRADER_ROLE", "交易员角色",
                UserType.TRADER, RoleScope.BUSINESS,
                List.of(PermissionCode.TRADE_ORDER_VIEW, PermissionCode.PORTFOLIO_VIEW),
                false
        );
    }

    public static Role anAdminRole() {
        return new Role(
                "role2", "ADMIN_ROLE", "管理员角色",
                UserType.SYSTEM_ADMIN, RoleScope.SYSTEM,
                List.of(PermissionCode.values()), false
        );
    }

    public static Role aCustomerRole() {
        return new Role(
                "role3", "CUSTOMER_ROLE", "客户角色",
                UserType.CUSTOMER, RoleScope.CUSTOM,
                List.of(PermissionCode.PORTFOLIO_VIEW, PermissionCode.AGREEMENT_VIEW),
                false
        );
    }

    // ==================== AuthSession ====================

    public static AuthSession aAuthSession() {
        return new AuthSession("token-testuser-TRADER", aTraderAccount(), aTraderRole(), List.of());
    }

    // ==================== TradeCurrencyAccount ====================

    public static final String DEFAULT_TCA_ID = "acc-001";

    public static TradeCurrencyAccount aTradeCurrencyAccount() {
        LocalDateTime now = LocalDateTime.now();
        return new TradeCurrencyAccount(
                DEFAULT_TCA_ID, "trader-001", "customer-001", "张三",
                "CNY", new BigDecimal("10000.00"), BigDecimal.ZERO, "OPEN", now, now
        );
    }

    // ==================== TradeTransaction ====================

    public static TradeTransaction aTradeTransaction() {
        return new TradeTransaction(
                "txn-001", "acc-001", "FREEZE",
                new BigDecimal("5000.00"), "BIZ-20240101-001",
                "冻结资金用于投资", LocalDateTime.now()
        );
    }
}
