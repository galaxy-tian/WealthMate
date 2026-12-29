package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.*;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.support.LedgerTraceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** A retry of a client request is not an advisory rebalance. Serialize on the wealth account. */
@Component
@RequiredArgsConstructor
class RetryClientPosting {
    private final TradeOrderMapper orders;
    private final WealthAccountMapper accounts;
    private final AccountLedgerService ledger;
    private final FundCharges charges;
    private final TradeFunding funding;
    private final com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper rules;

    void reserve(TradeOrder original, TradeOrder retry, TradeOrderItem line) {
        if (!"CLIENT_PURCHASE".equals(original.getSourceType())) return;
        var account = accounts.lockById(retry.getWealthAccountId());
        if (account == null || !"ACTIVE".equals(account.getStatus()) || !original.getProductId().equals(account.getProductId())
                || !"BUY".equals(line.getDirection()) || original.getClientAmount() == null || original.getClientFeeRate() == null)
            throw new BusinessException(409, "请先核对原申购与账户");
        var filled = orders.familyFilled(original.getId(), account.getId());
        var paid = orders.familyPaid(original.getId(), account.getId());
        boolean split = charges.splitPurchase(original);
        var originalPaidIn = orders.reservedPrincipal(original.getId(), account.getId());
        if (originalPaidIn.compareTo(orders.originalFilled(original.getId())) != 0
                || orders.reservedPrincipal(retry.getId(), account.getId()).signum() != 0
                || paid.compareTo(split ? charges.booked(original) : fee(filled, original)) != 0)
            throw new BusinessException(409, "原申请的本金释放、成交或收费凭证不符，未重新冻结");
        var amount = line.getAmount();
        var after = account.getAvailableCash().subtract(amount);
        BigDecimal extra = split ? FundCharges.charge(amount,charges.retryRate(original,retry.getOriginalFundId()),"").fee()
                : fee(filled.add(amount),original).subtract(paid);
        if (filled.add(amount).compareTo(original.getClientAmount()) > 0 || after.compareTo(extra) < 0)
            throw new BusinessException(409, "申购补单超出原申请或可用资金不足");
        ledger.createTransactionFlow(LedgerTraceContext.forOrder(retry, "BUY_FREEZE"), account.getId(), account.getCustomerId(),
                retry.getProductId(), "BUY_FREEZE", amount.negate(), account.getAvailableCash(), after, "补单重新冻结申购本金");
        account.setAvailableCash(after);
        account.setFrozenAmount(account.getFrozenAmount().add(amount));
        if (accounts.updateById(account) != 1) throw new BusinessException(409, "补单冻结未完成");
        ledger.createAssetSnapshot(account.getId());
    }

    boolean post(TradeOrder retry, WealthAccount account, DeliveryOrder delivery) {
        var original = orders.selectById(retry.getOriginalOrderId());
        if (original == null || !account.getId().equals(original.getWealthAccountId())) throw new BusinessException(409, "补单原账户不符");
        boolean buy = "CLIENT_PURCHASE".equals(original.getSourceType());
        if (!buy && !"CLIENT_REDEMPTION".equals(original.getSourceType())) return false;
        if (original.getClientAmount() == null || original.getClientFeeRate() == null || !"ACTIVE".equals(account.getStatus()))
            throw new BusinessException(409, "客户原申请或账户状态异常，未入账");
        var filled = delivery == null ? BigDecimal.ZERO : delivery.getConfirmedAmount();
        var cash = account.getAvailableCash();
        if (buy) {
            var reserved = orders.reservedPrincipal(retry.getId(), account.getId());
            if (reserved.signum() <= 0 || account.getFrozenAmount().compareTo(reserved) < 0
                    || reserved.compareTo(orders.retryPrincipal(retry.getId())) != 0 || reserved.compareTo(filled) < 0)
                throw new BusinessException(409, "申购补单冻结与本单申请不符");
            var released = reserved.subtract(filled);
            if (released.signum() > 0) ledger.createTransactionFlow(LedgerTraceContext.forOrder(retry, "BUY_RELEASE"),
                    account.getId(), account.getCustomerId(), retry.getProductId(), "BUY_RELEASE", released, cash, cash.add(released), "补单未成交本金释放");
            cash = cash.add(released);
            account.setFrozenAmount(account.getFrozenAmount().subtract(reserved));
        }
        if (delivery != null) {
            var total = orders.familyFilled(original.getId(), account.getId());
            var paid = orders.familyPaid(original.getId(), account.getId());
            boolean split = buy ? charges.splitPurchase(original) : charges.configured(original.getProductId(),"SELL");
            if ((buy && total.compareTo(original.getClientAmount()) > 0) || paid.compareTo(split ? charges.booked(original) : fee(total.subtract(filled), original)) != 0)
                throw new BusinessException(409, "原申请累计成交或费用凭证不符");
            var delta = buy ? BigDecimal.ZERO : filled;
            var type = buy ? "BUY_CONFIRM" : "REDEEM_CONFIRM";
            ledger.createTransactionFlow(LedgerTraceContext.forDelivery(retry, delivery, type), account.getId(),account.getCustomerId(),
                    retry.getProductId(),type,delta,cash,cash.add(delta),buy ? "补单冻结本金转持仓" : "赎回补单成交（扣费前）");
            cash = cash.add(delta);
            var quote = charges.settle(retry,delivery,buy ? original.getClientFeeRate() : TradeFeeRates.resolve(rules,original.getProductId(),"SELL"));
            if (split && buy) quote = FundCharges.charge(filled,charges.retryRate(original,retry.getOriginalFundId()),"按原申购明细的费率补收");
            var extra = split ? quote.fee() : fee(total,original).subtract(paid);
            if (extra.signum() > 0) {
                var key = buy ? "FEE_DEDUCT" : "FEE";
                var trace = LedgerTraceContext.forDelivery(retry,delivery,key);
                var flow = ledger.createTransactionFlow(trace,account.getId(),account.getCustomerId(),retry.getProductId(),key,
                        extra.negate(),cash,cash.subtract(extra),"补单累计成交费用差额");
                ledger.recordClientFee(trace,account.getId(),retry.getProductId(),flow.getId(),filled,extra,split ? quote.rate() : original.getClientFeeRate(),
                        buy ? "SUBSCRIPTION_FEE" : "REDEMPTION_FEE", split ? quote.note() : "按原申请累计成交额补收差额");
                cash = cash.subtract(extra);
                account.setTotalAsset(account.getTotalAsset().subtract(extra));
            }
            if (!buy) cash = funding.defer(retry, delivery, account, cash, extra);
        }
        account.setAvailableCash(cash);
        return true;
    }

    private BigDecimal fee(BigDecimal amount, TradeOrder order) {
        return amount.multiply(order.getClientFeeRate()).setScale(2, RoundingMode.HALF_UP);
    }
}
