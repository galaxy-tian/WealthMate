package com.example.advisor.client.service;

import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public final class ClientLabelSupport {

    private ClientLabelSupport() {
    }

    public static String disclosureTypeLabel(String value) {
        return switch (normalize(value)) {
            case "ANNOUNCEMENT" -> "产品公告";
            case "MONTHLY_REPORT" -> "月度报告";
            case "QUARTERLY_REPORT" -> "季度报告";
            case "RISK_NOTICE" -> "风险提示";
            case "POSITION_REPORT" -> "持仓报告";
            case "REBALANCE_NOTICE" -> "调仓通知";
            case "SERVICE_NOTICE" -> "投顾服务通知";
            default -> "信息披露";
        };
    }

    public static String reportTypeLabel(String value) {
        return "QUARTERLY".equals(normalize(value)) ? "季度报告" : "月度报告";
    }

    public static String readStatusLabel(String value) {
        return "READ".equals(normalize(value)) ? "已读" : "未读";
    }

    public static String visibilityScopeLabel(String value) {
        return switch (normalize(value)) {
            case "PRODUCT_HOLDERS" -> "产品持有人";
            case "TARGET_CUSTOMERS" -> "指定客户";
            default -> "全部客户";
        };
    }

    public static String snapshotTypeLabel(String value) {
        return "OPENING".equals(normalize(value)) ? "期初" : "期末";
    }

    public static String assetTypeLabel(String value) {
        return switch (normalize(value)) {
            case "EQUITY" -> "权益类";
            case "BOND", "FIXED_INCOME" -> "固收类";
            case "MONEY", "CASH" -> "货币现金类";
            case "FUND" -> "基金资产";
            case "PORTFOLIO" -> "组合资产";
            case "COMMODITY" -> "商品及另类";
            case "OVERSEAS" -> "海外资产";
            default -> "其他资产";
        };
    }

    public static String feeTypeLabel(String value) {
        return switch (normalize(value)) {
            case "ADVISORY_FEE", "SERVICE_FEE" -> "投顾服务费";
            case "SUBSCRIPTION_FEE", "BUY_FEE" -> "申购费";
            case "SUBSCRIPTION_REFUND" -> "申购费退还";
            case "REDEMPTION_FEE", "REDEEM_FEE" -> "赎回费";
            case "MANAGEMENT_FEE" -> "管理费";
            case "TRANSACTION_FEE", "TRADE_FEE" -> "交易费用";
            case "PERFORMANCE_FEE" -> "业绩报酬";
            default -> "其他费用";
        };
    }

    public static String feeStatusLabel(String value) {
        return switch (normalize(value)) {
            case "PENDING" -> "待扣收";
            case "RECORDED_ONLY" -> "仅记录";
            case "REFUNDED" -> "已退还";
            case "CANCELLED", "CANCELED" -> "已取消";
            default -> "已扣收";
        };
    }

    public static String tradeTypeLabel(String value) {
        return switch (normalize(value)) {
            case "BUY", "BUY_APPLY", "BUY_CONFIRM" -> "买入";
            case "REDEEM", "REDEEM_APPLY", "REDEEM_CONFIRM", "SELL" -> "赎回";
            case "AUTO_INVEST", "SIP", "定投" -> "定投";
            case "REBALANCE", "ACCOUNT_REBALANCE" -> "调仓";
            case "ERROR_RETRY" -> "差错补单";
            case "DIVIDEND" -> "分红";
            case "FEE" -> "费用扣收";
            default -> "其他交易";
        };
    }

    public static String orderStatusLabel(String value) {
        return switch (normalize(value)) {
            case "CREATED", "PENDING", "PENDING_APPROVAL", "SUBMITTED" -> "待确认";
            case "PROCESSING", "EXECUTING" -> "处理中";
            case "PARTIAL_CONFIRMED", "PARTIAL_SUCCESS" -> "部分确认";
            case "CONFIRMED", "SUCCESS", "COMPLETED" -> "已确认";
            case "FAILED" -> "失败";
            case "CANCELLED", "CANCELED" -> "已撤销";
            case "REJECTED" -> "已驳回";
            case "ACTIVE" -> "正常";
            case "OPEN" -> "开放";
            case "LISTED" -> "已上架";
            case "SUSPENDED" -> "已暂停";
            case "OFFLINE" -> "已下架";
            case "TERMINATED" -> "已终止";
            default -> "未知";
        };
    }

    public static String directionLabel(String value) {
        return switch (normalize(value)) {
            case "BUY" -> "买入";
            case "SELL" -> "卖出";
            default -> tradeTypeLabel(value);
        };
    }

    public static String fundTypeLabel(String value) {
        return switch (normalize(value)) {
            case "INDEX" -> "指数型";
            case "FOF" -> "FOF";
            case "MIXED" -> "混合型";
            case "STOCK", "EQUITY" -> "股票型";
            case "BOND" -> "债券型";
            case "MONEY", "CASH" -> "货币型";
            case "QDII" -> "QDII";
            case "COMMODITY" -> "商品型";
            default -> "其他类型";
        };
    }

    public static String riskLevelLabel(String value) {
        return switch (normalize(value)) {
            case "LOW", "1", "R1" -> "低风险";
            case "MEDIUM_LOW", "2", "R2" -> "中低风险";
            case "MEDIUM", "3", "R3" -> "中风险";
            case "MEDIUM_HIGH", "4", "R4" -> "中高风险";
            case "HIGH", "5", "R5" -> "高风险";
            default -> "未评级";
        };
    }

    public static String messageCategoryLabel(String value) {
        return switch (normalize(value)) {
            case "TRADE" -> "交易通知";
            case "RISK" -> "风险提示";
            case "REBALANCE" -> "调仓提醒";
            case "REPORT" -> "投顾报告";
            default -> "系统公告";
        };
    }

    public static String incomeTypeLabel(String value) {
        return switch (normalize(value)) {
            case "DAILY_INCOME", "DAILY" -> "当日收益";
            case "DIVIDEND" -> "分红收益";
            case "INTEREST" -> "利息收益";
            case "CAPITAL_GAIN" -> "资本利得";
            case "NAV_REVALUE" -> "净值重估";
              case "POSITION_INCOME" -> "持仓收益";
            default -> "其他收益";
        };
    }

    public static String transactionFlowTypeLabel(String value) {
        return switch (normalize(value)) {
            case "BUY", "BUY_APPLY", "SUBSCRIPTION" -> "买入支出";
            case "TRANSIT" -> "卖出转在途";
            case "CASH_ARRIVE" -> "卖出款到账";
            case "STAGE_HOLD" -> "调仓冻结";
            case "STAGE_RELEASE" -> "调仓解冻";
            case "BUY_FREEZE" -> "申购冻结";
            case "BUY_CONFIRM" -> "申购确认";
            case "BUY_RELEASE" -> "申购解冻";
            case "FEE_REFUND" -> "申购费退还";
            case "REDEEM_APPLY" -> "赎回申请";
            case "REDEEM_CONFIRM" -> "赎回确认";
            case "REDEEM", "SELL", "REDEMPTION", "REDEEM_ARRIVE", "REDEEM_SUCCESS" -> "赎回收入";
            case "DIVIDEND" -> "分红入账";
            case "FEE", "FEE_DEDUCT", "FEE_DEBIT", "SERVICE_FEE", "MANAGEMENT_FEE" -> "费用扣收";
            case "DEPOSIT" -> "充值入账";
            case "WITHDRAW" -> "提现出账";
            case "TRANSFER_IN" -> "转入";
            case "TRANSFER_OUT" -> "转出";
            default -> "其他流水";
        };
    }

    public static String priorityLabel(String value) {
        return switch (normalize(value)) {
            case "HIGH" -> "高优先级";
            case "MEDIUM" -> "中优先级";
            default -> "普通";
        };
    }

    public static String reportPeriodLabel(String reportType, String reportPeriod, LocalDate periodStart) {
        if ("QUARTERLY".equals(normalize(reportType))) {
            int year = periodStart == null ? Integer.parseInt(reportPeriod.substring(0, 4)) : periodStart.getYear();
            int quarter = periodStart == null ? Integer.parseInt(reportPeriod.substring(reportPeriod.length() - 1)) : ((periodStart.getMonthValue() - 1) / 3 + 1);
            return year + "年第" + chineseQuarter(quarter) + "季度";
        }
        if (periodStart != null) {
            return periodStart.getYear() + "年" + periodStart.getMonthValue() + "月";
        }
        return reportPeriod;
    }

    public static BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return safe(numerator).multiply(BigDecimal.valueOf(100)).divide(denominator, 6, RoundingMode.HALF_UP);
    }

    public static BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static String maskAccountNo(String accountNo) {
        if (!StringUtils.hasText(accountNo) || accountNo.length() <= 6) {
            return accountNo;
        }
        return accountNo.substring(0, 3) + "****" + accountNo.substring(accountNo.length() - 3);
    }

    public static String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : "";
    }

    private static String chineseQuarter(int quarter) {
        return switch (quarter) {
            case 1 -> "一";
            case 2 -> "二";
            case 3 -> "三";
            default -> "四";
        };
    }
}
