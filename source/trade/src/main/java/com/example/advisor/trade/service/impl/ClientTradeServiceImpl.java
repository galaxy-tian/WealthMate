package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.agreement.entity.AgreementTemplate;
import com.example.advisor.agreement.mapper.AgreementTemplateMapper;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.agreement.mapper.InvestmentAgreementMapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientAgreementResponse;
import com.example.advisor.client.entity.ClientIdentityVerification;
import com.example.advisor.client.mapper.ClientIdentityVerificationMapper;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.entity.ProductPerformance;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.portfolio.mapper.ProductPerformanceMapper;
import com.example.advisor.suitability.entity.SuitabilityCheck;
import com.example.advisor.suitability.mapper.SuitabilityCheckMapper;
import com.example.advisor.suitability.support.RiskLevelComparator;
import com.example.advisor.trade.dto.ClientPurchasePreviewRequest;
import com.example.advisor.trade.dto.ClientPurchaseSubmitRequest;
import com.example.advisor.trade.dto.ClientRedemptionPreviewRequest;
import com.example.advisor.trade.dto.ClientRedemptionSubmitRequest;
import com.example.advisor.trade.dto.ClientTradePreviewResponse;
import com.example.advisor.trade.dto.ClientTradeRequest;
import com.example.advisor.trade.dto.ClientTradeSubmitResponse;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.service.ClientTradeService;
import com.example.advisor.trade.support.BusinessNoAllocator;
import com.example.advisor.trade.support.LedgerTraceContext;
import lombok.RequiredArgsConstructor;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.service.TradeOrderService;
import org.springframework.transaction.annotation.Isolation;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ClientTradeServiceImpl implements ClientTradeService {

    private static final int ORDER_NO_INSERT_ATTEMPTS = 5;
    private static final int MONEY_SCALE = 2;
    private static final int SHARE_SCALE = 6;
    private final TradeCalendar calendar;
    private final TradeOrderService tradeOrderService;
    private final CustomerMapper customerMapper;
    private final CustomerRiskAssessmentMapper customerRiskAssessmentMapper;
    private final SuitabilityCheckMapper suitabilityCheckMapper;
    private final InvestmentAgreementMapper investmentAgreementMapper;
    private final AgreementTemplateMapper agreementTemplateMapper;
    private final ClientIdentityVerificationMapper identityVerificationMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioProductRuleMapper portfolioProductRuleMapper;
    private final PortfolioHoldingMapper portfolioHoldingMapper;
    private final ProductPerformanceMapper productPerformanceMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final FundMapper fundMapper;
    private final FundNavMapper fundNavMapper;
    private final AccountLedgerService accountLedgerService;
    private final ClientIdentityResolver clientIdentityResolver;
    private final RiskLevelComparator riskLevelComparator;
    private final BusinessNoAllocator businessNoAllocator;
    private final FundCharges fundCharges;

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long buyPortfolio(String authorization, ClientTradeRequest request) {
        ClientPurchaseSubmitRequest submitRequest = new ClientPurchaseSubmitRequest();
        submitRequest.setProductId(request == null ? null : request.getProductId());
        submitRequest.setAccountId(request == null ? null : request.getWealthAccountId());
        submitRequest.setAmount(request == null ? null : request.getAmount());
        submitRequest.setClientRequestId(request == null ? null : request.getClientRequestId());
        return submitPurchase(authorization, submitRequest).getOrderId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long redeemPortfolio(String authorization, ClientTradeRequest request) {
        ClientRedemptionSubmitRequest submitRequest = new ClientRedemptionSubmitRequest();
        submitRequest.setPositionId(request == null ? null : request.getWealthAccountId());
        // The compatibility endpoint accepts yuan, not portfolio units.
        if (request == null || request.getWealthAccountId() == null || request.getAmount() == null
                || request.getAmount().signum() <= 0 || request.getAmount().scale() > MONEY_SCALE) {
            throw new BusinessException(400, "赎回金额必须大于零且最多两位小数");
        }
        Long customerId = clientIdentityResolver.requireClient(authorization).getCustomerId();
        WealthAccount account = validatePositionAccount(request.getWealthAccountId(), customerId);
        if (request.getProductId() != null && !request.getProductId().equals(account.getProductId())) {
            throw new BusinessException(400, "账户与产品不匹配");
        }
        TradeOrder existing = findOrderByBusinessKey(businessKey(customerId, "REDEMPTION", request.getClientRequestId()));
        BigDecimal nav = existing != null && existing.getReferenceNav() != null ? existing.getReferenceNav()
                : latestProductNav(account.getProductId()).getNav();
        submitRequest.setShares(request.getAmount().divide(nav, SHARE_SCALE, RoundingMode.HALF_UP));
        submitRequest.setClientRequestId(request == null ? null : request.getClientRequestId());
        return submitRedemption(authorization, submitRequest).getOrderId();
    }

    @Override
    public ClientTradePreviewResponse previewPurchase(String authorization, ClientPurchasePreviewRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || request.getProductId() == null) {
            throw new BusinessException(400, "组合产品不能为空");
        }
        Customer customer = validateCustomer(client.getCustomerId());
        PortfolioProduct product = validateListedProduct(request.getProductId());
        WealthAccount account = resolveClientAccount(customer.getId(), product.getId(), request.getAccountId());
        PortfolioProductRule rule = getProductRule(product.getId());
        ClientTradePreviewResponse response = basePreview("PURCHASE", product, account);
        response.setAmount(request.getAmount());
        response.setAvailableCash(defaultZero(account.getAvailableCash()));
        response.setMinBuyAmount(rule == null ? null : rule.getMinBuyAmount());
        response.setAppendPurchase(hasPositions(account.getId()));
        response.setMinAppendAmount(rule == null ? null : rule.getMinAppendAmount() == null
                ? rule.getMinAdditionalAmount() : rule.getMinAppendAmount());
        BigDecimal amount = request.getAmount();
        BigDecimal feeRate = TradeFeeRates.rate(rule, "BUY");
        BigDecimal estimatedFee = calculateFee(amount, feeRate);
        response.setFeeRate(feeRate);
        response.setOriginalFeeRate(feeRate);
        response.setDiscountedFeeRate(feeRate);
        response.setFeeWaived(estimatedFee.compareTo(BigDecimal.ZERO) == 0 && feeRate.compareTo(BigDecimal.ZERO) == 0);
        response.setFeeDescription(purchaseFeeDescription(feeRate, estimatedFee));
        response.setEstimatedFee(estimatedFee);
        response.setEstimatedConfirmAmount(defaultZero(amount).setScale(2, RoundingMode.HALF_UP));
        response.setEstimatedTotalDebit(defaultZero(amount).add(estimatedFee).setScale(2, RoundingMode.HALF_UP));
        response.setEstimatedProcessTime(rule != null && rule.getBuyConfirmDays() != null
                ? "预计 T+" + rule.getBuyConfirmDays() + " 确认" : "预计 T+1 至 T+3 确认");
        planDates(response);
        if (amount != null && amount.signum() > 0 && amount.scale() <= MONEY_SCALE) {
            allocatePurchase(response, listProductHoldings(product.getId()));
            fundCharges.preview(response,true);
        }
        if("false".equals(portfolioProductMapper.allowsPurchase(product.getId())))
            response.getBlockingReasons().add("产品当前未开放申购");
        collectPurchaseBlocks(response, customer.getId(), product, account, rule, amount, response.getEstimatedFee());
        finishPreview(response);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ClientTradeSubmitResponse submitPurchase(String authorization, ClientPurchaseSubmitRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || request.getProductId() == null) {
            throw new BusinessException(400, "组合产品不能为空");
        }
        String businessKey = businessKey(client.getCustomerId(), "PURCHASE", request.getClientRequestId());
        tradeOrderMapper.lockClient(client.getCustomerId());
        TradeOrder existing = findOrderByBusinessKey(businessKey);
        if (existing != null) {
            return replay(existing, request.getClientRequestId(), request.getProductId(), request.getAccountId(),
                    existing.getClientAmount(), request.getAmount());
        }
        WealthAccount selected = resolveClientAccount(client.getCustomerId(), request.getProductId(), request.getAccountId());
        WealthAccount account = lockAccount(selected.getId(), client.getCustomerId());
        ClientPurchasePreviewRequest input = toPurchasePreview(request);
        input.setAccountId(account.getId());
        tradeOrderMapper.lockRules(account.getProductId());
        ClientTradePreviewResponse preview = previewPurchase(authorization, input);
        if(request.getRuleRevision()!=null && !request.getRuleRevision().equals(preview.getRuleRevision()))
            throw new BusinessException(409,"费率规则已更新，请重新试算");
        assertPreviewSubmittable(preview);
        TradeOrder order = recordRequest(preview, businessKey, "BUY", "CLIENT_PURCHASE");
        BigDecimal amount = preview.getAmount();
        BigDecimal fee = preview.getEstimatedFee();
        BigDecimal before = defaultZero(account.getAvailableCash());
        BigDecimal afterFreeze = before.subtract(amount);
        BigDecimal afterFee = afterFreeze.subtract(fee);
        if (afterFee.signum() < 0) throw new BusinessException(422, "账户可用余额不足");
        account.setAvailableCash(afterFee);
        account.setFrozenAmount(defaultZero(account.getFrozenAmount()).add(amount));
        account.setTotalAsset(defaultZero(account.getTotalAsset()).subtract(fee));
        if (wealthAccountMapper.updateById(account) != 1) throw new BusinessException(409, "账户更新失败");
        accountLedgerService.createTransactionFlow(LedgerTraceContext.forOrder(order, "BUY_FREEZE"),
                account.getId(), account.getCustomerId(), order.getProductId(), "BUY_FREEZE",
                amount.negate(), before, afterFreeze, "组合买入申请冻结本金");
        if (fee.signum() > 0) {
            LedgerTraceContext trace = LedgerTraceContext.forOrder(order, "FEE_DEDUCT");
            TransactionFlow debit = accountLedgerService.createTransactionFlow(trace, account.getId(), account.getCustomerId(),
                    order.getProductId(), "FEE_DEDUCT", fee.negate(), afterFreeze, afterFee, "申购费扣收");
            accountLedgerService.recordClientFee(trace, account.getId(), order.getProductId(), debit.getId(),
                    amount, fee, preview.getFeeRate(), "SUBSCRIPTION_FEE", preview.getComponentFees().isEmpty() ? "按申请本金扣收申购费，交割时不重复扣收" : "按各成分基金分别计费，显示综合费率");
        }
        accountLedgerService.createAssetSnapshot(account.getId());
        return toSubmitResponse(order, request.getClientRequestId(), false);
    }

    @Override
    public ClientTradePreviewResponse previewRedemption(String authorization, ClientRedemptionPreviewRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || request.getPositionId() == null) {
            throw new BusinessException(400, "持仓不能为空");
        }
        Customer customer = validateCustomer(client.getCustomerId());
        WealthAccount account = validatePositionAccount(request.getPositionId(), customer.getId());
        PortfolioProduct product = portfolioProductMapper.selectById(account.getProductId());
        if (product == null || !java.util.Set.of("LISTED", "ACTIVE", "OFFLINE", "SUSPENDED", "TERMINATED")
                .contains(String.valueOf(product.getStatus()))) throw new BusinessException(422, "组合状态异常，请联系运营人员核对持仓");
        PortfolioProductRule rule = getProductRule(product.getId());
        ProductPerformance price = latestProductNav(product.getId());
        BigDecimal nav = price.getNav();
        BigDecimal marketValue = positionMarketValue(account.getId());
        BigDecimal holdingShare = nav.compareTo(BigDecimal.ZERO) > 0 ? marketValue.divide(nav, 6, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal pendingShare = defaultZero(tradeOrderMapper.pendingRedemptionShares(account.getId(), nav))
                .setScale(SHARE_SCALE, RoundingMode.HALF_UP);
        BigDecimal availableShare = holdingShare.subtract(pendingShare).max(BigDecimal.ZERO);
        BigDecimal amount = request.getShares() == null ? null : request.getShares().multiply(nav).setScale(2, RoundingMode.HALF_UP);

        ClientTradePreviewResponse response = basePreview("REDEMPTION", product, account);
        response.setPositionId(account.getId());
        response.setShares(request.getShares());
        response.setAmount(amount);
        response.setReferenceNav(nav);
        response.setNavDate(price.getPerformanceDate());
        response.setHoldingShare(holdingShare);
        response.setPendingShare(pendingShare);
        response.setAvailableShare(availableShare);
        response.setMinRedeemAmount(rule == null ? null : rule.getMinRedeemAmount());
        BigDecimal rate = TradeFeeRates.rate(rule, "SELL");
        response.setFeeRate(rate);
        response.setEstimatedFee(calculateFee(amount, rate));
        response.setEstimatedConfirmAmount(defaultZero(amount).subtract(response.getEstimatedFee()));
        response.setEstimatedProcessTime(rule != null && rule.getRedeemConfirmDays() != null
                ? "预计 T+" + rule.getRedeemConfirmDays() + " 确认" : "预计 T+1 至 T+3 确认");
        planDates(response);
        if (fundingCalendar.enabled()) response.getNotices().add("卖出确认后净额先计入在途，实际到账以分批入账凭证为准。");
        if ("TERMINATED".equals(product.getStatus())) response.getBlockingReasons().add("组合已终止，请联系运营人员办理清退");
        if ("OFFLINE".equals(product.getStatus()) || "SUSPENDED".equals(product.getStatus()))
            response.getNotices().add("组合已停止新购，原有持仓仍按赎回规则办理退出。");
        if("false".equals(portfolioProductMapper.allowsRedemption(product.getId())))
            response.getNotices().add("产品未开放常规赎回，已有持仓依照存量退出规则办理");
        collectRedemptionBlocks(response, customer.getId(), product, account, rule, request.getShares(), amount, availableShare);
        if (amount != null && amount.signum() > 0 && request.getShares().compareTo(availableShare) <= 0
                && request.getShares().scale() <= SHARE_SCALE) {
            allocateRedemption(response, redeemablePositions(account.getId()), marketValue);
            fundCharges.preview(response,false);
        }
        finishPreview(response);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ClientTradeSubmitResponse submitRedemption(String authorization, ClientRedemptionSubmitRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || request.getPositionId() == null) {
            throw new BusinessException(400, "持仓不能为空");
        }
        String businessKey = businessKey(client.getCustomerId(), "REDEMPTION", request.getClientRequestId());
        tradeOrderMapper.lockClient(client.getCustomerId());
        TradeOrder existing = findOrderByBusinessKey(businessKey);
        if (existing != null) {
            return replay(existing, request.getClientRequestId(), existing.getProductId(), request.getPositionId(),
                    existing.getClientShares(), request.getShares());
        }
        WealthAccount account = lockAccount(request.getPositionId(), client.getCustomerId());
        tradeOrderMapper.lockRules(account.getProductId());
        ClientTradePreviewResponse preview = previewRedemption(authorization, toRedemptionPreview(request));
        if(request.getRuleRevision()!=null && !request.getRuleRevision().equals(preview.getRuleRevision()))
            throw new BusinessException(409,"费率规则已更新，请重新试算");
        assertPreviewSubmittable(preview);
        TradeOrder order = recordRequest(preview, businessKey, "REDEEM", "CLIENT_REDEMPTION");
        BigDecimal cash = defaultZero(account.getAvailableCash());
        accountLedgerService.createTransactionFlow(LedgerTraceContext.forOrder(order, "REDEEM_APPLY"),
                account.getId(), account.getCustomerId(), order.getProductId(), "REDEEM_APPLY",
                BigDecimal.ZERO, cash, cash, "赎回申请已受理，尚未到账");
        return toSubmitResponse(order, request.getClientRequestId(), false);
    }

    private final FundingCalendar fundingCalendar;

    private WealthAccount lockAccount(Long id, Long customerId) {
        WealthAccount account = wealthAccountMapper.lockById(id);
        if (account == null || !customerId.equals(account.getCustomerId()) || Boolean.TRUE.equals(account.getIsTestData())
                || !("OPEN".equals(account.getStatus()) || "ACTIVE".equals(account.getStatus()))) {
            throw new BusinessException(404, "持仓不存在或无权操作");
        }
        return account;
    }

    private ClientTradeSubmitResponse replay(TradeOrder order, String id, Long productId, Long accountId,
                                             BigDecimal saved, BigDecimal requested) {
        if (!Objects.equals(order.getProductId(), productId)
                || (accountId != null && !accountId.equals(order.getWealthAccountId()))
                || requested == null || saved == null || requested.compareTo(saved) != 0
                || !order.getBusinessKey().endsWith(":" + id.trim())) {
            throw new BusinessException(409, "请求号已用于其他申请，请先核对原委托");
        }
        return toSubmitResponse(order, id, true);
    }

    private TradeOrder recordRequest(ClientTradePreviewResponse preview, String key, String type, String source) {
        TradeOrder order = createSubmittedOrder(preview, type, key, source);
        List<TradeOrderItem> items = new ArrayList<>();
        for (var allocation : preview.getAllocations()) {
            TradeOrderItem item = new TradeOrderItem();
            item.setOrderId(order.getId());
            item.setFundId(allocation.fundId());
            item.setDirection("BUY".equals(type) ? "BUY" : "SELL");
            item.setAmount(allocation.amount());
            item.setShareAmount(allocation.shares());
            item.setStatus("SUBMITTED");
            items.add(item);
        }
        batchInsertItems(items);
        if ("BUY".equals(type)) fundCharges.freeze(order.getId(), preview.getComponentRates());
        tradeOrderService.initializeClientDeliveries(order.getId());
        return order;
    }

    @Override
    public ClientTradeSubmitResponse resultByClientRequestId(String authorization, String tradeType, String clientRequestId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        TradeOrder order = findOrderByBusinessKey(businessKey(client.getCustomerId(), normalizeTradeType(tradeType), clientRequestId));
        if (order == null) {
            throw new BusinessException(404, "未查询到该请求对应的委托结果");
        }
        return toSubmitResponse(order, clientRequestId, true);
    }

    private ClientPurchasePreviewRequest toPurchasePreview(ClientPurchaseSubmitRequest request) {
        ClientPurchasePreviewRequest previewRequest = new ClientPurchasePreviewRequest();
        previewRequest.setProductId(request.getProductId());
        previewRequest.setAmount(request.getAmount());
        return previewRequest;
    }

    private ClientRedemptionPreviewRequest toRedemptionPreview(ClientRedemptionSubmitRequest request) {
        ClientRedemptionPreviewRequest previewRequest = new ClientRedemptionPreviewRequest();
        previewRequest.setPositionId(request.getPositionId());
        previewRequest.setShares(request.getShares());
        return previewRequest;
    }

    private ClientTradePreviewResponse basePreview(String tradeType, PortfolioProduct product, WealthAccount account) {
        ClientTradePreviewResponse response = new ClientTradePreviewResponse();
        response.setTradeType(tradeType);
        response.setProductId(product.getId());
        response.setRuleRevision(tradeOrderMapper.activeRule(product.getId()));
        response.setProductName(product.getProductName());
        response.setProductRiskLevel(product.getRiskLevel());
        response.setProductRiskLevelLabel(ClientLabelSupport.riskLevelLabel(product.getRiskLevel()));
        response.setCustomerId(account.getCustomerId());
        response.setCustomerNo(account.getCustomerNo());
        response.setCustomerName(account.getCustomerName());
        response.setAccountId(account.getId());
        response.setAccountNo(account.getAccountNo());
        response.setAccountName("财富账户 " + account.getAccountNo());
        response.setAccountDisplayName(paymentAccountDisplay(account));
        return response;
    }

    private void collectPurchaseBlocks(ClientTradePreviewResponse response, Long customerId, PortfolioProduct product,
                                       WealthAccount account, PortfolioProductRule rule, BigDecimal amount, BigDecimal estimatedFee) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            response.getBlockingReasons().add("买入金额必须大于 0");
        } else {
            if (amount.scale() > MONEY_SCALE) {
                response.getBlockingReasons().add("买入金额最多支持两位小数");
            }
            BigDecimal minimum = response.getAppendPurchase() ? response.getMinAppendAmount() : response.getMinBuyAmount();
            if (minimum != null && amount.compareTo(minimum) < 0) {
                response.getBlockingReasons().add(response.getAppendPurchase() ? "买入金额低于最低追加金额" : "买入金额低于起投金额");
            }
            BigDecimal totalDebit = amount.add(defaultZero(estimatedFee));
            if (defaultZero(account.getAvailableCash()).compareTo(totalDebit) < 0) {
                response.getBlockingReasons().add("账户可用余额不足");
            }
        }
        if (rule == null) response.getBlockingReasons().add("组合暂无有效交易规则，暂不能提交");
        collectCommonTradeBlocks(response, customerId, product.getId());
    }

    private void collectRedemptionBlocks(ClientTradePreviewResponse response, Long customerId, PortfolioProduct product,
                                         WealthAccount account, PortfolioProductRule rule, BigDecimal shares,
                                         BigDecimal amount, BigDecimal availableShare) {
        if (CollectionUtils.isEmpty(redeemablePositions(account.getId()))) {
            response.getBlockingReasons().add("账户没有可赎回持仓");
        }
        if (shares == null || shares.compareTo(BigDecimal.ZERO) <= 0) {
            response.getBlockingReasons().add("赎回份额必须大于 0");
        } else {
            if (shares.scale() > SHARE_SCALE) {
                response.getBlockingReasons().add("赎回份额最多支持六位小数");
            }
            if (availableShare != null && shares.compareTo(availableShare) > 0) {
                response.getBlockingReasons().add("赎回份额超过可赎回份额");
            }
        }
        if (amount != null && amount.signum() == 0) response.getBlockingReasons().add("预计赎回金额不足一分");
        if (shares != null && shares.signum() > 0 && rule != null) {
            if (rule.getMinRedeemShare() != null && shares.compareTo(rule.getMinRedeemShare()) < 0)
                response.getBlockingReasons().add("低于最低赎回份额");
            boolean full = shares.compareTo(response.getHoldingShare()) == 0;
            if (Boolean.FALSE.equals(full ? rule.getAllowFullRedeem() : rule.getAllowPartialRedeem()))
                response.getBlockingReasons().add(full ? "产品不允许全部赎回" : "产品不允许部分赎回");
        }
        if (rule != null && amount != null && rule.getMinRedeemAmount() != null && amount.compareTo(rule.getMinRedeemAmount()) < 0) {
            response.getBlockingReasons().add("赎回金额低于最低赎回金额");
        }
        if (rule != null && rule.getLockPeriodDays() != null && account.getCreatedAt() != null
                && account.getCreatedAt().plusDays(rule.getLockPeriodDays()).isAfter(LocalDateTime.now())) {
            response.getBlockingReasons().add("组合产品仍在锁定期内，不能赎回");
        }
        if (rule == null) response.getBlockingReasons().add("组合暂无有效交易规则，暂不能提交");
        // A sale of an owned position does not grant a new advisory mandate.
        CustomerRiskAssessment assessment = latestValidAssessment(customerId);
        boolean matched = assessment != null && riskLevelComparator.matches(assessment.getRiskLevel(), product.getRiskLevel());
        response.setSuitabilityPassed(matched);
        if (!matched) response.getNotices().add("测评已失效或风险等级不匹配。您仍可申请赎回，新增申购需重新核验。");
        response.setAgreementsSigned(missingAgreements(customerId, product.getId()).isEmpty());
        response.setIdentityVerified(true); // identity and ownership verified by requireClient + validatePositionAccount
        if (!response.getAgreementsSigned()) response.getNotices().add("当前协议不满足新购条件，本次仅处理本人存量持仓退出。");
    }

    private void collectCommonTradeBlocks(ClientTradePreviewResponse response, Long customerId, Long productId) {
        boolean purchaseTrade = "PURCHASE".equals(ClientLabelSupport.normalize(response.getTradeType()));
        CustomerRiskAssessment assessment = latestValidAssessment(customerId);
        boolean riskMatched = false;
        if (assessment == null) {
            response.setSuitabilityPassed(false);
            response.getBlockingReasons().add("客户未完成有效风险测评");
        } else {
            riskMatched = riskLevelComparator.matches(assessment.getRiskLevel(), response.getProductRiskLevel());
            if (!riskMatched) {
                response.getBlockingReasons().add("客户风险等级低于组合产品风险等级");
            }
        }

        SuitabilityCheck latest = latestSuitability(customerId, productId);
        LocalDateTime expiry = suitabilityExpireAt(latest, assessment);
        boolean passed = latest != null && "PASS".equals(latest.getCheckResult()) && latest.getCheckedAt() != null
                && expiry != null && expiry.isAfter(LocalDateTime.now());
        response.setSuitabilityPassed(riskMatched && (!purchaseTrade || passed));
        response.setSuitabilityCheckedAt(latest == null ? null : latest.getCheckedAt());
        response.setSuitabilityExpireAt(expiry);
        if (purchaseTrade && !passed) response.getBlockingReasons().add("适当性检查未通过或已过期");

        List<ClientAgreementResponse> missing = missingAgreements(customerId, productId);
        response.getMissingAgreements().addAll(missing);
        response.setAgreementsSigned(missing.isEmpty());
        response.setAgreementSignedAt(latestSignedAgreementAt(customerId, productId));

        ClientIdentityVerification identityVerification = latestIdentityVerification(customerId, productId);
        boolean identityVerified = !purchaseTrade || identityVerification != null;
        response.setIdentityVerified(identityVerified);
        if (identityVerification != null) {
            response.setIdentityVerifiedAt(identityVerification.getVerifiedAt());
        }
        if (!identityVerified) {
            response.getBlockingReasons().add("身份验证未完成");
        }
        if (!missing.isEmpty()) {
            response.getBlockingReasons().add("交易前需完成必签协议确认");
        }
    }

    private void planDates(ClientTradePreviewResponse response) {
        if (calendar.enabled()) {
            try {
                var plan=calendar.preview(response.getProductId(), "PURCHASE".equals(response.getTradeType()) ? "BUY" : "SELL",calendar.instructionTime());
                response.setSchedule(plan);
                response.setEstimatedProcessTime("预计 T+"+plan.confirmDays()+" 确认，实际以交割回报为准");
            } catch (BusinessException e) {
                response.getBlockingReasons().add(e.getMessage());
            }
        }
    }

    private void finishPreview(ClientTradePreviewResponse response) {
        response.setAllowSubmit(response.getBlockingReasons().isEmpty()
                && ("REDEMPTION".equals(response.getTradeType()) || (Boolean.TRUE.equals(response.getSuitabilityPassed())
                && Boolean.TRUE.equals(response.getAgreementsSigned())))
                && Boolean.TRUE.equals(response.getIdentityVerified()));
    }

    private void assertPreviewSubmittable(ClientTradePreviewResponse preview) {
        if (!Boolean.TRUE.equals(preview.getAllowSubmit())) {
            String reason = !preview.getBlockingReasons().isEmpty()
                    ? preview.getBlockingReasons().get(0)
                    : (!preview.getMissingAgreements().isEmpty() ? "存在未签署协议" : "当前交易暂不可提交");
            throw new BusinessException(422, reason);
        }
    }

    private WealthAccount resolveClientAccount(Long customerId, Long productId, Long accountId) {
        WealthAccount account = wealthAccountMapper.selectOne(new LambdaQueryWrapper<WealthAccount>()
                .eq(accountId != null, WealthAccount::getId, accountId)
                .eq(WealthAccount::getCustomerId, customerId)
                .eq(WealthAccount::getProductId, productId)
                .eq(WealthAccount::getIsTestData, false)
                .in(WealthAccount::getStatus, "ACTIVE", "OPEN")
                .orderByAsc(WealthAccount::getId)
                .last("LIMIT 1"));
        if (account == null) {
            throw new BusinessException(404, "当前客户未开通该组合财富账户");
        }
        return account;
    }

    private WealthAccount validatePositionAccount(Long positionId, Long customerId) {
        WealthAccount account = wealthAccountMapper.selectById(positionId);
        if (account == null
                || !customerId.equals(account.getCustomerId())
                || Boolean.TRUE.equals(account.getIsTestData())
                || (!"ACTIVE".equals(ClientLabelSupport.normalize(account.getStatus())) && !"OPEN".equals(ClientLabelSupport.normalize(account.getStatus())))) {
            throw new BusinessException(404, "持仓不存在或无权操作");
        }
        return account;
    }

    private String paymentAccountDisplay(WealthAccount account) {
        String accountNo = StringUtils.hasText(account.getAccountNo()) ? account.getAccountNo() : String.valueOf(account.getId());
        BigDecimal available = defaultZero(account.getAvailableCash()).setScale(2, RoundingMode.HALF_UP);
        String owner = StringUtils.hasText(account.getCustomerName()) ? account.getCustomerName().trim() : "财富账户 " + accountNo;
        return owner + "-财富账户（可用资金 " + available.toPlainString() + " 元）";
    }

    private SuitabilityCheck latestSuitability(Long customerId, Long productId) {
        return suitabilityCheckMapper.selectOne(new LambdaQueryWrapper<SuitabilityCheck>()
                .eq(SuitabilityCheck::getCustomerId, customerId)
                .eq(SuitabilityCheck::getProductId, productId)
                .orderByDesc(SuitabilityCheck::getCheckedAt)
                .orderByDesc(SuitabilityCheck::getId)
                .last("LIMIT 1"));
    }

    private ClientIdentityVerification latestIdentityVerification(Long customerId, Long productId) {
        ClientIdentityVerification latest = identityVerificationMapper.selectOne(new LambdaQueryWrapper<ClientIdentityVerification>()
                .eq(ClientIdentityVerification::getCustomerId, customerId)
                .eq(ClientIdentityVerification::getProductId, productId)
                .eq(ClientIdentityVerification::getVerificationScene, "PURCHASE")
                .orderByDesc(ClientIdentityVerification::getVerifiedAt)
                .orderByDesc(ClientIdentityVerification::getId)
                .last("LIMIT 1"));
        return latest != null && "VERIFIED".equals(latest.getStatus()) && latest.getVerifiedAt() != null ? latest : null;
    }

    private CustomerRiskAssessment latestValidAssessment(Long customerId) {
        return customerRiskAssessmentMapper.selectOne(new LambdaQueryWrapper<CustomerRiskAssessment>()
                .eq(CustomerRiskAssessment::getCustomerId, customerId)
                .eq(CustomerRiskAssessment::getStatus, "VALID")
                .gt(CustomerRiskAssessment::getExpireTime, LocalDateTime.now())
                .orderByDesc(CustomerRiskAssessment::getAssessTime)
                .orderByDesc(CustomerRiskAssessment::getId)
                .last("LIMIT 1"));
    }

    private List<ClientAgreementResponse> missingAgreements(Long customerId, Long productId) {
        return agreementTemplateMapper.selectList(new LambdaQueryWrapper<AgreementTemplate>()
                        .eq(AgreementTemplate::getStatus, "ACTIVE")
                        .notLike(AgreementTemplate::getTemplateCode, "DEMO")
                        .notLike(AgreementTemplate::getTemplateCode, "E2E")
                        .notLike(AgreementTemplate::getTemplateCode, "TEST")
                        .orderByAsc(AgreementTemplate::getTemplateCode)
                        .orderByDesc(AgreementTemplate::getId))
                .stream()
                .filter(template -> investmentAgreementMapper.selectCount(new LambdaQueryWrapper<InvestmentAgreement>()
                        .eq(InvestmentAgreement::getCustomerId, customerId)
                        .eq(InvestmentAgreement::getProductId, productId)
                        .eq(InvestmentAgreement::getTemplateId, template.getId())
                        .eq(InvestmentAgreement::getSignedVersion, template.getVersion())
                        .eq(InvestmentAgreement::getStatus, "SIGNED")) == 0)
                .map(template -> {
                    ClientAgreementResponse item = new ClientAgreementResponse();
                    item.setAgreementId(template.getId());
                    item.setTemplateId(template.getId());
                    item.setProductId(productId);
                    item.setTemplateCode(template.getTemplateCode());
                    item.setTemplateName(template.getTemplateName());
                    item.setVersion(template.getVersion());
                    item.setStatus("UNSIGNED");
                    item.setSigned(false);
                    item.setUpdatedAt(template.getUpdatedAt() == null ? template.getCreatedAt() : template.getUpdatedAt());
                    return item;
                })
                .toList();
    }

    private LocalDateTime latestSignedAgreementAt(Long customerId, Long productId) {
        InvestmentAgreement agreement = investmentAgreementMapper.selectOne(new LambdaQueryWrapper<InvestmentAgreement>()
                .eq(InvestmentAgreement::getCustomerId, customerId)
                .eq(InvestmentAgreement::getProductId, productId)
                .eq(InvestmentAgreement::getStatus, "SIGNED")
                .orderByDesc(InvestmentAgreement::getSignedAt)
                .orderByDesc(InvestmentAgreement::getId)
                .last("LIMIT 1"));
        return agreement == null ? null : agreement.getSignedAt();
    }

    private LocalDateTime suitabilityExpireAt(SuitabilityCheck check, CustomerRiskAssessment assessment) {
        if (check == null || check.getCheckedAt() == null) {
            return assessment == null ? null : assessment.getExpireTime();
        }
        LocalDateTime defaultExpireAt = check.getCheckedAt().plusYears(1);
        if (assessment == null || assessment.getExpireTime() == null) {
            return defaultExpireAt;
        }
        return assessment.getExpireTime().isBefore(defaultExpireAt) ? assessment.getExpireTime() : defaultExpireAt;
    }

    private ProductPerformance latestProductNav(Long productId) {
        ProductPerformance performance = productPerformanceMapper.selectOne(new LambdaQueryWrapper<ProductPerformance>()
                .eq(ProductPerformance::getProductId, productId)
                .gt(ProductPerformance::getNav, BigDecimal.ZERO)
                .le(ProductPerformance::getPerformanceDate, java.time.LocalDate.now())
                .orderByDesc(ProductPerformance::getPerformanceDate)
                .orderByDesc(ProductPerformance::getId)
                .last("LIMIT 1"));
        if (performance == null) throw new BusinessException(422, "组合暂无有效参考净值，暂不能赎回");
        return performance;
    }

    private BigDecimal positionMarketValue(Long accountId) {
        return redeemablePositions(accountId).stream()
                .map(position -> defaultZero(position.getMarketValue()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<AccountPosition> redeemablePositions(Long accountId) {
        return accountPositionMapper.selectList(new LambdaQueryWrapper<AccountPosition>()
                .gt(AccountPosition::getMarketValue, BigDecimal.ZERO)
                .eq(AccountPosition::getWealthAccountId, accountId)
                .gt(AccountPosition::getShareAmount, BigDecimal.ZERO)
                .orderByAsc(AccountPosition::getId));
    }

    static BigDecimal normalizedWeight(BigDecimal weight) {
        BigDecimal value = weight == null ? BigDecimal.ZERO : weight;
        return value.compareTo(BigDecimal.ONE) > 0 ? value.movePointLeft(2) : value;
    }

    private BigDecimal calculateFee(BigDecimal amount, BigDecimal feeRate) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return amount.multiply(defaultZero(feeRate)).setScale(2, RoundingMode.HALF_UP);
    }

    private String purchaseFeeDescription(BigDecimal feeRate, BigDecimal estimatedFee) {
        if (defaultZero(feeRate).compareTo(BigDecimal.ZERO) <= 0) {
            return "当前产品未配置申购费率，本次预计申购费为 0.00 元。";
        }
        return "按产品申购费率 " + rateText(feeRate) + " 计算，预计申购费 "
                + defaultZero(estimatedFee).setScale(2, RoundingMode.HALF_UP).toPlainString() + " 元。";
    }

    private String rateText(BigDecimal rate) {
        return defaultZero(rate)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString() + "%";
    }

    private String normalizeTradeType(String tradeType) {
        String normalized = ClientLabelSupport.normalize(tradeType);
        if ("BUY".equals(normalized) || "PURCHASE".equals(normalized)) {
            return "PURCHASE";
        }
        if ("REDEEM".equals(normalized) || "REDEMPTION".equals(normalized)) {
            return "REDEMPTION";
        }
        throw new BusinessException(400, "交易类型不支持");
    }

    private String businessKey(Long customerId, String tradeType, String clientRequestId) {
        if (!StringUtils.hasText(clientRequestId)) {
            throw new BusinessException(400, "clientRequestId 不能为空");
        }
        String normalized = clientRequestId.trim();
        if (normalized.length() > 64 || !normalized.matches("[A-Za-z0-9._:-]+")) {
            throw new BusinessException(400, "clientRequestId 格式不正确");
        }
        return "CLIENT:" + customerId + ":" + normalizeTradeType(tradeType) + ":" + normalized;
    }

    private TradeOrder findOrderByBusinessKey(String businessKey) {
        return tradeOrderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getBusinessKey, businessKey)
                .last("LIMIT 1"));
    }

    private ClientTradeSubmitResponse toSubmitResponse(TradeOrder order, String clientRequestId, boolean duplicated) {
        PortfolioProduct product = portfolioProductMapper.selectById(order.getProductId());
        List<TradeOrderItem> items = tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, order.getId()));
        ClientTradeSubmitResponse response = new ClientTradeSubmitResponse();
        response.setOrderId(order.getId());
        response.setOrderNo(order.getOrderNo());
        response.setOrderType(order.getOrderType());
        response.setOrderTypeLabel(ClientLabelSupport.tradeTypeLabel(order.getOrderType()));
        response.setStatus(order.getStatus());
        response.setStatusLabel(ClientLabelSupport.orderStatusLabel(order.getStatus()));
        response.setProductId(order.getProductId());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setAmount(order.getClientAmount() != null ? order.getClientAmount() : items.stream()
                .map(TradeOrderItem::getAmount).map(this::defaultZero).reduce(BigDecimal.ZERO, BigDecimal::add));
        response.setShares(order.getClientShares());
        response.setFeeRate(order.getClientFeeRate());
        response.setEstimatedFee(order.getClientFee());
        if ("BUY".equals(order.getOrderType()) && order.getClientFee() != null) {
            response.setEstimatedTotalDebit(response.getAmount().add(order.getClientFee()));
            response.setFeeDescription(purchaseFeeDescription(order.getClientFeeRate(), order.getClientFee()));
        }
        response.setClientRequestId(clientRequestId);
        response.setDuplicated(duplicated);
        response.setSubmittedAt(order.getSubmittedAt());
        return response;
    }

    private Customer validateCustomer(Long customerId) {
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null || !"ACTIVE".equals(customer.getStatus())) {
            throw new BusinessException(404, "客户不存在或状态不可用");
        }
        return customer;
    }

    private PortfolioProduct validateListedProduct(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        if (!"LISTED".equals(product.getStatus()) && !"ACTIVE".equals(product.getStatus())) {
            throw new BusinessException(400, "组合产品未上架，不能交易");
        }
        return product;
    }

    private PortfolioProductRule getProductRule(Long productId) {
        return portfolioProductRuleMapper.selectOne(new LambdaQueryWrapper<PortfolioProductRule>()
                .eq(PortfolioProductRule::getProductId, productId)
                .eq(PortfolioProductRule::getStatus, "ACTIVE")
                .last("LIMIT 1"));
    }

    private boolean hasPositions(Long accountId) {
        return accountPositionMapper.selectCount(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId, accountId)
                .gt(AccountPosition::getShareAmount, BigDecimal.ZERO)) > 0;
    }

    private List<PortfolioHolding> listProductHoldings(Long productId) {
        List<PortfolioHolding> holdings = portfolioHoldingMapper.selectList(new LambdaQueryWrapper<PortfolioHolding>()
                .eq(PortfolioHolding::getProductId, productId)
                .orderByAsc(PortfolioHolding::getSortNo)
                .orderByAsc(PortfolioHolding::getId));
        if (CollectionUtils.isEmpty(holdings)) {
            throw new BusinessException(400, "组合产品没有配置成分基金");
        }
        return holdings;
    }

    private TradeOrder createSubmittedOrder(ClientTradePreviewResponse preview, String orderType, String businessKey, String sourceType) {
        for (int attempt = 1; attempt <= ORDER_NO_INSERT_ATTEMPTS; attempt++) {
            TradeOrder order = new TradeOrder();
            order.setOrderNo(businessNoAllocator.nextTradeOrderNo());
            order.setTaskId(null);
            order.setProductId(preview.getProductId());
            order.setWealthAccountId(preview.getAccountId());
            order.setClientAmount(preview.getAmount());
            order.setClientShares(preview.getShares());
            order.setReferenceNav(preview.getReferenceNav());
            order.setClientFeeRate(preview.getFeeRate());
            order.setClientFee(preview.getEstimatedFee());
            order.setBusinessKey(businessKey);
            order.setOrderType(orderType);
            order.setSourceType(sourceType);
            order.setStatus("SUBMITTED");
            order.setSubmittedAt(calendar.instructionTime());
            try {
                tradeOrderMapper.insert(order);
                tradeOrderMapper.captureRule(order.getId(),order.getProductId(),preview.getRuleRevision());
            } catch (DuplicateKeyException ex) {
                if (findOrderByBusinessKey(businessKey) != null || attempt == ORDER_NO_INSERT_ATTEMPTS) {
                    throw ex;
                }
                continue;
            }
            if (order.getId() == null) {
                throw new BusinessException(500, "交易单生成失败");
            }
            return order;
        }
        throw new BusinessException(409, "交易单号生成冲突，请重试");
    }

    private void batchInsertItems(List<TradeOrderItem> items) {
        if (CollectionUtils.isEmpty(items)) {
            throw new BusinessException(400, "交易明细不能为空");
        }
        int inserted = tradeOrderItemMapper.batchInsert(items);
        if (inserted != items.size()) {
            throw new BusinessException(500, "交易明细生成失败");
        }
    }

    // Round cumulative targets, not each leg independently: the last leg takes the residual.
    private void allocatePurchase(ClientTradePreviewResponse preview, List<PortfolioHolding> holdings) {
        BigDecimal weight = BigDecimal.ZERO;
        BigDecimal allocated = BigDecimal.ZERO;
        Set<Long> ids = new java.util.HashSet<>();
        for (PortfolioHolding holding : holdings) {
            BigDecimal ratio = normalizedWeight(holding.getTargetWeight());
            if (ratio.signum() == 0) continue;
            if (ratio.signum() < 0 || !ids.add(holding.getFundId())) throw new BusinessException(422, "组合成分或权重无效");
            weight = weight.add(ratio);
            BigDecimal target = preview.getAmount().multiply(weight).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal leg = target.subtract(allocated);
            allocated = target;
            Fund fund = fundMapper.selectById(holding.getFundId());
            if (fund == null) throw new BusinessException(422, "组合成分基金不存在");
            BigDecimal shares = leg.divide(getLatestNav(fund), SHARE_SCALE, RoundingMode.HALF_UP);
            addAllocation(preview, fund, leg, shares);
        }
        if (weight.compareTo(BigDecimal.ONE) != 0) throw new BusinessException(422, "组合成分权重合计必须为 100%");
    }

    private void allocateRedemption(ClientTradePreviewResponse preview, List<AccountPosition> positions, BigDecimal total) {
        BigDecimal cumulative = BigDecimal.ZERO;
        BigDecimal allocated = BigDecimal.ZERO;
        for (AccountPosition position : positions) {
            cumulative = cumulative.add(position.getMarketValue());
            BigDecimal target = preview.getAmount().multiply(cumulative).divide(total, MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal leg = target.subtract(allocated);
            allocated = target;
            Fund fund = fundMapper.selectById(position.getFundId());
            if (fund == null) throw new BusinessException(422, "持仓基金不存在");
            BigDecimal shares = position.getShareAmount().multiply(preview.getShares())
                    .divide(preview.getHoldingShare(), SHARE_SCALE, RoundingMode.HALF_UP);
            addAllocation(preview, fund, leg, shares);
        }
    }

    private void addAllocation(ClientTradePreviewResponse preview, Fund fund, BigDecimal leg, BigDecimal shares) {
        if (leg.signum() <= 0 || shares.signum() <= 0) {
            preview.getBlockingReasons().add("交易数量过小，无法分配到成分基金");
            return;
        }
        preview.getAllocations().add(new ClientTradePreviewResponse.Allocation(fund.getId(), fund.getFundCode(),
                fund.getFundName(), leg, shares));
    }

    private BigDecimal getLatestNav(Fund fund) {
        Long fundId = fund.getId();
        if (fund.getLatestNav() != null && fund.getLatestNav().compareTo(BigDecimal.ZERO) > 0) {
            return fund.getLatestNav();
        }
        FundNav latestNav = fundNavMapper.selectOne(new LambdaQueryWrapper<FundNav>()
                .eq(FundNav::getFundId, fundId)
                .gt(FundNav::getNav, BigDecimal.ZERO)
                .orderByDesc(FundNav::getNavDate)
                .orderByDesc(FundNav::getId)
                .last("LIMIT 1"));
        if (latestNav != null && latestNav.getNav() != null && latestNav.getNav().compareTo(BigDecimal.ZERO) > 0) {
            return latestNav.getNav();
        }
        throw new BusinessException(400, "基金缺少最新净值，无法生成交易明细: " + fundId);
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

}
