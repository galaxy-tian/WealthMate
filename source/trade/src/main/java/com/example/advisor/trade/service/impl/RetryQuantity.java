package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.ErrorTradeActionRequest;
import com.example.advisor.trade.dto.RetrySummary;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Buy by amount at the target NAV. A sell must stay within both remaining limits. */
record RetryQuantity(BigDecimal amount, BigDecimal shares) {
    static RetryQuantity of(RetrySummary cap, ErrorTradeActionRequest request, BigDecimal nav) {
        var amount = request == null ? null : request.getAdjustedAmount();
        var shares = request == null ? null : request.getAdjustedShare();
        var left = cap.getRemainingAmount();
        if (cap.isShareBased()) {
            var limit = cap.getRemainingShare();
            if (shares == null) shares = limit;
            check(shares, limit, "份额");
            var expected = left.multiply(shares).divide(limit, 6, RoundingMode.HALF_UP);
            if (amount != null && expected.compareTo(amount) != 0)
                throw new BusinessException(400, "赎回补单金额应按剩余份额等比例计算");
            amount = expected;
            if (shares.compareTo(limit) < 0 && amount.compareTo(left) == 0)
                throw new BusinessException(400, "剩余金额过小，请按全部剩余份额补单");
        } else {
            if (shares != null) throw new BusinessException(400, "买入按金额补单，不能指定份额");
            if (amount == null) amount = left;
            if (nav == null || nav.signum() <= 0) throw new BusinessException(409, "目标基金缺少有效净值");
            shares = amount.divide(nav, 6, RoundingMode.HALF_UP);
            if (shares.signum() <= 0) throw new BusinessException(400, "本次补单金额无法折算为有效份额");
        }
        check(amount, left, "金额");
        return new RetryQuantity(amount.setScale(6, RoundingMode.UNNECESSARY), shares);
    }

    private static void check(BigDecimal value, BigDecimal limit, String label) {
        if (value.signum() <= 0 || value.stripTrailingZeros().scale() > 6 || value.compareTo(limit) > 0)
            throw new BusinessException(400, "补单" + label + "须大于零、最多六位小数且不能超过可补上限 " + limit.toPlainString());
    }
}
