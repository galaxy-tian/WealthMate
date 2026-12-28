package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.agreement.mapper.InvestmentAgreementMapper;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.dto.AccountDeviationItemResponse;
import com.example.advisor.trade.dto.AccountDeviationResponse;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.dto.WealthAccountOpenRequest;
import com.example.advisor.trade.dto.WealthAccountQueryRequest;
import com.example.advisor.trade.dto.WealthAccountListMetric;
import com.example.advisor.trade.dto.PurchasePosting;
import com.example.advisor.trade.dto.WealthAccountResponse;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.service.WealthAccountService;
import com.example.advisor.trade.support.BusinessNoGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WealthAccountServiceImpl implements WealthAccountService {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;

    private final WealthAccountMapper wealthAccountMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final CustomerMapper customerMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioHoldingMapper portfolioHoldingMapper;
    private final FundMapper fundMapper;
    private final InvestmentAgreementMapper investmentAgreementMapper;
    private final AccountLedgerService accountLedgerService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long openAccount(WealthAccountOpenRequest request) {
        if (request.getCustomerId() == null) {
            throw new BusinessException(400, "客户ID不能为空");
        }
        if (request.getProductId() == null) {
            throw new BusinessException(400, "组合产品ID不能为空");
        }
        if (request.getAgreementId() == null) {
            throw new BusinessException(400, "协议ID不能为空");
        }
        BigDecimal initialAmount = request.getInitialAmount() == null ? BigDecimal.ZERO : request.getInitialAmount();
        if (initialAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "初始金额不能小于0");
        }

        customerMapper.lockOpening(request.getCustomerId());
        Customer customer = customerMapper.selectById(request.getCustomerId());
        if (customer == null || !"ACTIVE".equals(customer.getStatus())) {
            throw new BusinessException(404, "客户不存在或状态不可用");
        }
        PortfolioProduct product = portfolioProductMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        if (!"LISTED".equals(product.getStatus()) && !"ACTIVE".equals(product.getStatus())) {
            throw new BusinessException(400, "组合产品未上架，不能开户");
        }
        InvestmentAgreement agreement = investmentAgreementMapper.selectById(request.getAgreementId());
        if (agreement == null) {
            throw new BusinessException(404, "投顾协议不存在");
        }
        if (!request.getCustomerId().equals(agreement.getCustomerId()) || !request.getProductId().equals(agreement.getProductId())) {
            throw new BusinessException(400, "协议与客户或组合产品不匹配");
        }
        if (!"SIGNED".equals(agreement.getStatus())) {
            throw new BusinessException(400, "协议未签署或已失效，不能开户");
        }
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes() instanceof org.springframework.web.context.request.ServletRequestAttributes ctx
                && ctx.getRequest().getAttribute("boundCustomer")!=null) {
            BigDecimal cash=customerMapper.openingCash();
            if(cash==null || initialAmount.compareTo(cash)!=0) throw new BusinessException(409,"实训初始资金配置已更新，请刷新开户页");
            if(!"VALID".equals(customerMapper.assessmentState(customer.getId()))
                    || !new com.example.advisor.suitability.support.RiskLevelComparator().matches(customer.getRiskLevel(),product.getRiskLevel()))
                throw new BusinessException(400,"请完成有效的风险测评并选择匹配的产品");
            if(!Boolean.TRUE.equals(customerMapper.canOpen(customer.getId(),product.getId()))) throw new BusinessException(400,"请完成身份核验并签署当前版本的协议");
        }
        Long existing = wealthAccountMapper.selectCount(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, request.getCustomerId())
                .eq(WealthAccount::getProductId, request.getProductId())
                .eq(WealthAccount::getStatus, "ACTIVE"));
        if (existing > 0) {
            throw new BusinessException(400, "同一客户同一组合产品已存在有效财富账户");
        }

        WealthAccount account = new WealthAccount();
        account.setCustomerId(customer.getId());
        account.setAccountNo(BusinessNoGenerator.next("WA", countAccountNo()));
        account.setCustomerNo(customer.getCustomerNo());
        account.setCustomerName(customer.getCustomerName());
        account.setProductId(product.getId());
        account.setStatus("ACTIVE");
        account.setAvailableCash(initialAmount);
        account.setFrozenAmount(BigDecimal.ZERO);
        account.setTotalAsset(initialAmount);
        int inserted = wealthAccountMapper.insert(account);
        if (inserted != 1 || account.getId() == null) {
            throw new BusinessException(500, "财富账户创建失败");
        }

        if (initialAmount.compareTo(BigDecimal.ZERO) > 0) {
            accountLedgerService.createTransactionFlow(account.getId(), customer.getId(), product.getId(), "OPEN_ACCOUNT",
                    initialAmount, BigDecimal.ZERO, initialAmount, "财富账户开户初始入金（实训模拟）");
        }
        accountLedgerService.createAssetSnapshot(account.getId());
        return account.getId();
    }

    @Override
    public PageResult<WealthAccountResponse> searchAccounts(WealthAccountQueryRequest request) {
        Page<WealthAccountResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<WealthAccountResponse> resultPage = wealthAccountMapper.selectAccountPage(page, request);
        List<WealthAccountResponse> records = enrichListAccounts(resultPage.getRecords());
        return PageResult.<WealthAccountResponse>builder()
                .records(records)
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public WealthAccountResponse getDetail(Long wealthAccountId) {
        WealthAccount account = getRequiredAccount(wealthAccountId);
        PortfolioProduct product = portfolioProductMapper.selectById(account.getProductId());
        WealthAccountResponse response = new WealthAccountResponse();
        response.setWealthAccountId(account.getId());
        response.setCustomerId(account.getCustomerId());
        response.setAccountNo(account.getAccountNo());
        response.setCustomerNo(account.getCustomerNo());
        response.setCustomerName(account.getCustomerName());
        response.setProductId(account.getProductId());
        response.setProductCode(product == null ? null : product.getProductCode());
        response.setProductName(product == null ? null : product.getProductName());
        response.setStatus(account.getStatus());
        response.setIsTestData(account.getIsTestData());
        response.setAvailableCash(account.getAvailableCash());
        response.setFrozenAmount(account.getFrozenAmount());
        response.setTotalAsset(account.getTotalAsset());
        response.setCreatedAt(account.getCreatedAt());
        return enrichAccount(response);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchasePosting> purchasePostings(Long wealthAccountId) {
        WealthAccount account = getRequiredAccount(wealthAccountId);
        return wealthAccountMapper.selectPurchasePostings(account.getId(), account.getProductId());
    }

    @Override
    public List<WealthAccountResponse> listByCustomer(Long customerId) {
        WealthAccountQueryRequest request = new WealthAccountQueryRequest();
        request.setCustomerId(customerId);
        request.setPageNo(1);
        request.setPageSize(200);
        return searchAccounts(request).getRecords();
    }

    @Override
    public List<AccountPositionResponse> listPositions(Long wealthAccountId) {
        getRequiredAccount(wealthAccountId);
        return accountPositionMapper.selectPositionList(wealthAccountId);
    }

    @Override
    public AccountDeviationResponse analyzeDeviation(Long wealthAccountId) {
        WealthAccount account = getRequiredAccount(wealthAccountId);
        PortfolioProduct product = portfolioProductMapper.selectById(account.getProductId());
        List<AccountPositionResponse> positions = accountPositionMapper.selectPositionList(wealthAccountId);
        List<PortfolioHolding> standards = portfolioHoldingMapper.selectList(new LambdaQueryWrapper<PortfolioHolding>()
                .eq(PortfolioHolding::getProductId, account.getProductId())
                .orderByAsc(PortfolioHolding::getSortNo)
                .orderByAsc(PortfolioHolding::getId));

        Map<Long, AccountPositionResponse> positionMap = positions.stream().filter(i -> defaultZero(i.getShareAmount()).signum() > 0)
                .collect(Collectors.toMap(AccountPositionResponse::getFundId, Function.identity(), (left, right) -> {
                    left.setShareAmount(left.getShareAmount().add(right.getShareAmount()));
                    left.setMarketValue(defaultZero(left.getMarketValue()).add(defaultZero(right.getMarketValue())));
                    return left;
                }));
        Map<Long, PortfolioHolding> standardMap = standards.stream()
                .collect(Collectors.toMap(PortfolioHolding::getFundId, Function.identity(), (left, right) -> right));
        Set<Long> fundIds = new LinkedHashSet<>();
        fundIds.addAll(standardMap.keySet());
        fundIds.addAll(positionMap.keySet());

        AccountDeviationResponse response = new AccountDeviationResponse();
        response.setAccountId(account.getId());
        response.setAccountNo(account.getAccountNo());
        response.setProductId(account.getProductId());
        response.setProductName(product == null ? null : product.getProductName());
        response.setTotalAsset(defaultZero(account.getTotalAsset()));
        response.setAvailableAmount(defaultZero(account.getAvailableCash()));

        BigDecimal maxDeviation = BigDecimal.ZERO;
        for (Long fundId : fundIds) {
            AccountDeviationItemResponse item = buildDeviationItem(
                    fundId, standardMap.get(fundId), positionMap.get(fundId), response.getTotalAsset());
            response.getDeviations().add(item);
            if (standardMap.containsKey(fundId)) {
                response.getStandardHoldings().add(item);
            }
            if (positionMap.containsKey(fundId)) {
                response.getCurrentHoldings().add(item);
            }
            maxDeviation = maxDeviation.max(defaultZero(item.getWeightDeviation()).abs());
        }
        response.setMaxDeviation(maxDeviation);
        response.setRiskStatus(maxDeviation.compareTo(BigDecimal.valueOf(0.10)) > 0 ? "WARNING" : "PASS");
        if (response.getDeviations().stream().anyMatch(item -> "MISSING".equals(item.getDeviationStatus()))) {
            response.getRiskMessages().add("账户存在标准组合基金缺失，需要补足目标持仓。");
        }
        if (response.getDeviations().stream().anyMatch(item -> "EXTRA".equals(item.getDeviationStatus()))) {
            response.getRiskMessages().add("账户存在非标准持仓，建议在调仓中逐步卖出。");
        }
        if (response.getRiskMessages().isEmpty()) {
            response.getRiskMessages().add("账户持仓与标准组合偏离处于可控范围。");
        }
        return response;
    }

    private AccountDeviationItemResponse buildDeviationItem(Long fundId, PortfolioHolding standard,
                                                            AccountPositionResponse position, BigDecimal totalAsset) {
        Fund fund = fundMapper.selectById(fundId);
        BigDecimal standardWeight = standard == null ? BigDecimal.ZERO : defaultZero(standard.getTargetWeight());
        BigDecimal currentMarketValue = position == null ? BigDecimal.ZERO : defaultZero(position.getMarketValue());
        BigDecimal currentWeight = totalAsset.compareTo(BigDecimal.ZERO) > 0
                ? currentMarketValue.divide(totalAsset, 6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal targetMarketValue = totalAsset.multiply(standardWeight).setScale(6, RoundingMode.HALF_UP);
        BigDecimal deviation = currentWeight.subtract(standardWeight).setScale(6, RoundingMode.HALF_UP);
        BigDecimal adjustment = targetMarketValue.subtract(currentMarketValue).setScale(6, RoundingMode.HALF_UP);

        AccountDeviationItemResponse item = new AccountDeviationItemResponse();
        item.setFundId(fundId);
        item.setFundCode(fund == null ? (position == null ? null : position.getFundCode()) : fund.getFundCode());
        item.setFundName(fund == null ? (position == null ? null : position.getFundName()) : fund.getFundName());
        item.setStandardWeight(standardWeight);
        item.setCurrentWeight(currentWeight);
        item.setWeightDeviation(deviation);
        item.setCurrentMarketValue(currentMarketValue);
        item.setTargetMarketValue(targetMarketValue);
        item.setDeviationStatus(resolveDeviationStatus(standardWeight, currentWeight, deviation));
        item.setAdjustmentDirection(resolveDirection(adjustment));
        item.setAdjustmentAmount(adjustment.abs());
        item.setCurrentShare(position == null ? BigDecimal.ZERO : position.getShareAmount());
        item.setEstimatedShare(resolveShare(fund, adjustment.abs()));
        item.setAdjustmentReason(reasonText(item.getDeviationStatus()));
        return item;
    }

    private WealthAccountResponse enrichAccount(WealthAccountResponse response) {
        if (response == null || response.getWealthAccountId() == null) {
            return response;
        }
        AccountDeviationResponse deviation = analyzeDeviation(response.getWealthAccountId());
        response.setHoldingFundCount(deviation.getCurrentHoldings().size());
        response.setMaxDeviation(deviation.getMaxDeviation());
        response.setRiskLevel(deviation.getRiskStatus());
        response.setDeviationStatus(deviation.getMaxDeviation().compareTo(BigDecimal.valueOf(0.05)) > 0 ? "偏离待调仓" : "基本匹配");
        return response;
    }

    private List<WealthAccountResponse> enrichListAccounts(List<WealthAccountResponse> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        List<Long> accountIds = records.stream()
                .map(WealthAccountResponse::getWealthAccountId)
                .filter(id -> id != null)
                .toList();
        if (accountIds.isEmpty()) {
            return records;
        }
        Map<Long, WealthAccountListMetric> metrics = wealthAccountMapper.selectAccountListMetrics(accountIds).stream()
                .collect(Collectors.toMap(WealthAccountListMetric::getWealthAccountId, Function.identity(), (left, right) -> left));
        for (WealthAccountResponse response : records) {
            WealthAccountListMetric metric = metrics.get(response.getWealthAccountId());
            BigDecimal maxDeviation = metric == null ? BigDecimal.ZERO : defaultZero(metric.getMaxDeviation());
            response.setHoldingFundCount(metric == null || metric.getHoldingFundCount() == null ? 0 : metric.getHoldingFundCount());
            response.setMaxDeviation(maxDeviation);
            response.setRiskLevel(maxDeviation.compareTo(BigDecimal.valueOf(0.10)) > 0 ? "WARNING" : "PASS");
            response.setDeviationStatus(maxDeviation.compareTo(BigDecimal.valueOf(0.05)) > 0 ? "偏离待调仓" : "基本匹配");
        }
        return records;
    }

    private WealthAccount getRequiredAccount(Long wealthAccountId) {
        WealthAccount account = wealthAccountMapper.selectById(wealthAccountId);
        if (account == null) {
            throw new BusinessException(404, "财富账户不存在");
        }
        return account;
    }

    static String resolveDeviationStatus(BigDecimal standardWeight, BigDecimal currentWeight, BigDecimal deviation) {
        if (standardWeight.compareTo(BigDecimal.ZERO) > 0 && currentWeight.compareTo(BigDecimal.ZERO) == 0) {
            return "MISSING";
        }
        if (standardWeight.compareTo(BigDecimal.ZERO) == 0 && currentWeight.compareTo(BigDecimal.ZERO) > 0) {
            return "EXTRA";
        }
        if (deviation.compareTo(BigDecimal.valueOf(0.03)) > 0) {
            return "OVERWEIGHT";
        }
        if (deviation.compareTo(BigDecimal.valueOf(-0.03)) < 0) {
            return "UNDERWEIGHT";
        }
        return "MATCHED";
    }

    private String resolveDirection(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.valueOf(1)) >= 0) {
            return "BUY";
        }
        if (amount.compareTo(BigDecimal.valueOf(-1)) <= 0) {
            return "SELL";
        }
        return "HOLD";
    }

    private String reasonText(String status) {
        if ("MISSING".equals(status)) return "标准组合包含该基金，账户尚未持有，建议买入。";
        if ("EXTRA".equals(status)) return "账户持有非标准组合基金，建议卖出。";
        if ("OVERWEIGHT".equals(status)) return "当前权重高于标准权重，建议卖出降低偏离。";
        if ("UNDERWEIGHT".equals(status)) return "当前权重低于标准权重，建议买入补足权重。";
        return "偏离较小，保持现有持仓。";
    }

    private BigDecimal resolveShare(Fund fund, BigDecimal amount) {
        BigDecimal nav = fund == null || fund.getLatestNav() == null || fund.getLatestNav().compareTo(BigDecimal.ZERO) <= 0
                ? null : fund.getLatestNav();
        if (nav == null) return null;
        return amount.divide(nav, 6, RoundingMode.HALF_UP);
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private long countAccountNo() {
        String prefix = "WA" + LocalDate.now().format(DAY_FORMATTER);
        return wealthAccountMapper.selectCount(new LambdaQueryWrapper<WealthAccount>()
                .likeRight(WealthAccount::getAccountNo, prefix));
    }
}
