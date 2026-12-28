package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import java.math.BigDecimal;
import java.util.Locale;

/** Shared by the planning estimate and the settlement ledger. */
final class TradeFeeRates {
    private TradeFeeRates() {}

    static BigDecimal resolve(PortfolioProductRuleMapper portfolioProductRuleMapper, Long productId, String orderType) {
        PortfolioProductRule rule = portfolioProductRuleMapper.selectOne(new LambdaQueryWrapper<PortfolioProductRule>()
                .eq(PortfolioProductRule::getProductId, productId)
                .eq(PortfolioProductRule::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        return rate(rule, orderType);
    }

    static BigDecimal rate(PortfolioProductRule rule, String orderType) {
        if (rule == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal typedRate = switch (String.valueOf(orderType).toUpperCase(Locale.ROOT)) {
            case "BUY", "SUBSCRIBE" -> rule.getBuyFeeRate();
            case "REDEEM", "SELL" -> rule.getRedeemFeeRate();
            default -> throw new BusinessException(409, "交易计费必须指定买卖方向");
        };
        // The original dataset also used bare decimal strings for a single transaction rate.
        if (typedRate == null && rule.getFeeRule() != null && rule.getFeeRule().trim().matches("[0-9]+([.][0-9]+)?"))
            typedRate = new BigDecimal(rule.getFeeRule().trim());
        String text = ("SELL".equals(orderType)||"REDEEM".equals(orderType)) && rule.getRedeemRule()!=null
                && rule.getRedeemRule().matches(".*(赎回|卖出).*%.*") ? rule.getRedeemRule() : rule.getFeeRule();
        if (typedRate == null && text != null) {
            String prefix = "BUY".equals(orderType) || "SUBSCRIBE".equals(orderType) ? "申购|买入" : "赎回|卖出";
            var match = java.util.regex.Pattern.compile("(?:"+prefix+")(?:费用|费率|费)?[ ：:]*([0-9]+(?:[.][0-9]+)?) *%")
                    .matcher(text);
            if (match.find()) typedRate = new BigDecimal(match.group(1)).movePointLeft(2);
        }
        if (typedRate == null) throw new BusinessException(409,"该产品未配置交易费率，请先完成规则复核");
        if (typedRate.signum() < 0 || typedRate.compareTo(BigDecimal.ONE) > 0)
            throw new BusinessException(409, "交易费率无效，请核对产品设置");
        return typedRate;
    }

    static BigDecimal estimate(PortfolioProductRuleMapper rules, Long id, BigDecimal buy, BigDecimal sell) {
        return buy.multiply(resolve(rules,id,"BUY")).setScale(2, java.math.RoundingMode.HALF_UP)
                .add(sell.multiply(resolve(rules,id,"SELL")).setScale(2, java.math.RoundingMode.HALF_UP));
    }

}
