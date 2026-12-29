package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.support.PortfolioDiagnosisCalculator;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.suitability.support.RiskLevelComparator;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.dto.WealthAccountResponse;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.service.WealthAccountService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PortfolioDiagnosisServiceImplTest {

    @Mock
    private ClientIdentityResolver clientIdentityResolver;
    @Mock
    private WealthAccountService wealthAccountService;
    @Mock
    private AccountLedgerService accountLedgerService;
    @Mock
    private PortfolioProductService portfolioProductService;
    @Mock
    private CustomerMapper customerMapper;
    @Mock
    private CustomerRiskAssessmentMapper customerRiskAssessmentMapper;
    @Mock
    private AiRiskContextService riskContextService;

    private PortfolioDiagnosisServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PortfolioDiagnosisServiceImpl(
                clientIdentityResolver,
                wealthAccountService,
                accountLedgerService,
                portfolioProductService,
                riskContextService,
                new RiskLevelComparator(),
                new PortfolioDiagnosisCalculator());
        lenient().when(riskContextService.latestFormalValid(any())).thenReturn(Optional.empty());
    }

    @Test
    void diagnoseReturnsDeterministicSummaryForAuthenticatedClient() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "C4");
        WealthAccountResponse account = account(11L, 1L, 21L, "稳健组合", "100000.00", "20000.00");
        when(wealthAccountService.listByCustomer(1L)).thenReturn(List.of(account));
        when(accountLedgerService.searchAssets(11L, 1, 1)).thenReturn(assetPage("120000.00", "20000.00", "100000.00"));
        when(wealthAccountService.listPositions(11L)).thenReturn(List.of(
                position(101L, "基金1", "20000.00", "18000.00"),
                position(102L, "基金2", "20000.00", "18000.00"),
                position(103L, "基金3", "20000.00", "18000.00"),
                position(104L, "基金4", "20000.00", "18000.00"),
                position(105L, "基金5", "20000.00", "18000.00")
        ));
        when(portfolioProductService.getProductDetail(21L)).thenReturn(product("R4",
                holding(101L, "EQUITY", 4),
                holding(102L, "BOND", 2),
                holding(103L, "MONEY", 1),
                holding(104L, "QDII", 4),
                holding(105L, "COMMODITY", 3)));

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertEquals(new BigDecimal("120000.000000"), response.getAccountSummary().getTotalAsset());
        assertEquals(new BigDecimal("20000.000000"), response.getAccountSummary().getAvailableCash());
        assertEquals(new BigDecimal("100000.000000"), response.getAccountSummary().getPositionMarketValue());
        assertEquals(5, response.getAccountSummary().getHoldingCount());
        assertEquals(new BigDecimal("10000.000000"), response.getAccountSummary().getTotalFloatingProfitLoss());
        assertEquals(new BigDecimal("11.111111"), response.getAccountSummary().getTotalReturnRate());
        assertEquals(new BigDecimal("20.000000"), response.getHoldings().get(0).getWeight());
        assertEquals(new BigDecimal("11.111111"), response.getHoldings().get(0).getReturnRate());
        assertEquals(5, response.getAssetAllocation().size());
        assertEquals("C4", response.getRiskSummary().getCustomerRiskLevel());
        assertEquals("R4", response.getRiskSummary().getPortfolioRiskLevel());
        assertEquals(Boolean.TRUE, response.getRiskSummary().getMatched());
        assertFalse(hasWarning(response, "SINGLE_HOLDING_CONCENTRATION"));
        assertFalse(hasWarning(response, "TOP_THREE_CONCENTRATION"));
    }

    @Test
    void diagnoseOnlyLoadsCurrentAuthenticatedCustomerData() {
        mockAuthenticatedClient(3L);
        when(wealthAccountService.listByCustomer(3L)).thenReturn(List.of());

        service.diagnose("auth");

        verify(wealthAccountService).listByCustomer(3L);
    }

    @Test
    void diagnoseReturnsNoPositionWarningForEmptyPositions() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "MEDIUM");
        WealthAccountResponse account = account(11L, 1L, 21L, "稳健组合", "0.00", "0.00");
        when(wealthAccountService.listByCustomer(1L)).thenReturn(List.of(account));
        when(accountLedgerService.searchAssets(11L, 1, 1)).thenReturn(emptyAssetPage());
        when(wealthAccountService.listPositions(11L)).thenReturn(List.of());
        when(portfolioProductService.getProductDetail(21L)).thenReturn(product("R2"));

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertEquals(0, response.getAccountSummary().getHoldingCount());
        assertTrue(response.getHoldings().isEmpty());
        assertTrue(response.getAssetAllocation().isEmpty());
        assertTrue(hasWarning(response, "NO_POSITION"));
        assertNull(response.getRiskSummary().getMatched());
    }

    @Test
    void diagnoseAllowsMissingRiskProfile() {
        mockAuthenticatedClient(1L);
        mockSingleHoldingProduct("R2", "10000.00", "9000.00");

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertNull(response.getRiskSummary().getCustomerRiskLevel());
        assertNull(response.getRiskSummary().getMatched());
        assertTrue(hasWarning(response, "MISSING_RISK_PROFILE"));
    }

    @Test
    void diagnoseMarksMissingProductRiskAsUncertain() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "HIGH");
        mockSingleHoldingProduct(null, "10000.00", "9000.00");

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertNull(response.getRiskSummary().getMatched());
        assertTrue(hasWarning(response, "MISSING_PRODUCT_RISK"));
    }

    @Test
    void diagnoseWarnsWhenSingleHoldingConcentrationExceedsThreshold() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "HIGH");
        mockSingleHoldingProduct("R2", "10000.00", "9000.00");

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertEquals(new BigDecimal("100.000000"), response.getConcentration().getMaxSingleHoldingWeight());
        assertTrue(hasWarning(response, "SINGLE_HOLDING_CONCENTRATION"));
    }

    @Test
    void diagnoseWarnsWhenTopThreeConcentrationExceedsThreshold() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "HIGH");
        WealthAccountResponse account = account(11L, 1L, 21L, "稳健组合", "100000.00", "0.00");
        when(wealthAccountService.listByCustomer(1L)).thenReturn(List.of(account));
        when(accountLedgerService.searchAssets(11L, 1, 1)).thenReturn(emptyAssetPage());
        when(wealthAccountService.listPositions(11L)).thenReturn(List.of(
                position(101L, "基金1", "25000.00", "20000.00"),
                position(102L, "基金2", "25000.00", "20000.00"),
                position(103L, "基金3", "25000.00", "20000.00"),
                position(104L, "基金4", "25000.00", "20000.00")
        ));
        when(portfolioProductService.getProductDetail(21L)).thenReturn(product("R2",
                holding(101L, "EQUITY", 2),
                holding(102L, "BOND", 2),
                holding(103L, "MONEY", 1),
                holding(104L, "QDII", 2)));

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertEquals(new BigDecimal("75.000000"), response.getConcentration().getTopThreeHoldingWeight());
        assertFalse(hasWarning(response, "SINGLE_HOLDING_CONCENTRATION"));
        assertTrue(hasWarning(response, "TOP_THREE_CONCENTRATION"));
    }

    @Test
    void diagnoseReturnsRiskMismatchWarning() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "LOW");
        mockSingleHoldingProduct("R4", "10000.00", "9000.00");

        PortfolioDiagnosisResponse response = service.diagnose("auth");

        assertEquals(Boolean.FALSE, response.getRiskSummary().getMatched());
        assertTrue(hasWarning(response, "RISK_LEVEL_MISMATCH"));
    }

    @Test
    void diagnoseDoesNotDivideByZeroWhenPositionMarketValueIsZero() {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "HIGH");
        mockSingleHoldingProduct("R2", "0.00", "0.00");

        PortfolioDiagnosisResponse response = assertDoesNotThrow(() -> service.diagnose("auth"));

        assertEquals(new BigDecimal("0.000000"), response.getHoldings().get(0).getWeight());
        assertNull(response.getHoldings().get(0).getReturnRate());
        assertTrue(hasWarning(response, "INCOMPLETE_POSITION_DATA"));
    }

    @Test
    void responseDoesNotContainCustomerIdentityFields() throws JsonProcessingException {
        mockAuthenticatedClient(1L);
        mockRiskContext(1L, "HIGH");
        mockSingleHoldingProduct("R2", "10000.00", "9000.00");

        PortfolioDiagnosisResponse response = service.diagnose("auth");
        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(response);

        assertFalse(json.contains("张三"));
        assertFalse(json.contains("13900000000"));
        assertFalse(json.contains("secret@example.com"));
        assertFalse(json.contains("customerId"));
        assertFalse(json.contains("accountId"));
        assertFalse(json.contains("token"));
    }

    @Test
    void unauthenticatedRequestUsesExistingAuthException() {
        when(clientIdentityResolver.requireClient("auth"))
                .thenThrow(new BusinessException(401, "未登录，请先登录"));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.diagnose("auth"));

        assertEquals(401, ex.getCode());
        verifyNoInteractions(wealthAccountService, accountLedgerService, portfolioProductService);
    }

    private void mockSingleHoldingProduct(String productRiskLevel, String marketValue, String costAmount) {
        WealthAccountResponse account = account(11L, 1L, 21L, "稳健组合", marketValue, "0.00");
        when(wealthAccountService.listByCustomer(1L)).thenReturn(List.of(account));
        when(accountLedgerService.searchAssets(11L, 1, 1)).thenReturn(emptyAssetPage());
        when(wealthAccountService.listPositions(11L)).thenReturn(List.of(position(101L, "基金1", marketValue, costAmount)));
        when(portfolioProductService.getProductDetail(21L)).thenReturn(product(productRiskLevel, holding(101L, "EQUITY", 2)));
    }

    private void mockAuthenticatedClient(Long customerId) {
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder()
                        .userId(99L)
                        .customerId(customerId)
                        .customerName("客户姓名")
                        .mobile("139****0000")
                        .build());
    }

    private void mockRiskContext(Long customerId, String riskLevel) {
        AiRiskContext context = new AiRiskContext();
        context.setAssessmentId(202L);
        context.setRiskLevel(riskLevel);
        context.setRiskLevelLabel(riskLevel);
        context.setTotalScore(new BigDecimal("92.00"));
        context.setAssessedAt(LocalDateTime.now());
        context.setValidUntil(LocalDateTime.now().plusDays(30));
        context.setStatus("VALID");
        context.setValid(true);
        when(riskContextService.latestFormalValid(customerId)).thenReturn(Optional.of(context));
    }

    private Customer customer(String name, String mobile, String email, String riskLevel) {
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setCustomerName(name);
        customer.setMobile(mobile);
        customer.setEmail(email);
        customer.setRiskLevel(riskLevel);
        customer.setStatus("ACTIVE");
        return customer;
    }

    private CustomerRiskAssessment assessment(String riskLevel) {
        CustomerRiskAssessment assessment = new CustomerRiskAssessment();
        assessment.setCustomerId(1L);
        assessment.setRiskLevel(riskLevel);
        assessment.setStatus("VALID");
        assessment.setAssessTime(LocalDateTime.now());
        assessment.setExpireTime(LocalDateTime.now().plusDays(1));
        return assessment;
    }

    private WealthAccountResponse account(Long accountId, Long customerId, Long productId, String productName,
                                          String totalAsset, String availableCash) {
        WealthAccountResponse account = new WealthAccountResponse();
        account.setWealthAccountId(accountId);
        account.setCustomerId(customerId);
        account.setProductId(productId);
        account.setProductName(productName);
        account.setTotalAsset(new BigDecimal(totalAsset));
        account.setAvailableCash(new BigDecimal(availableCash));
        account.setStatus("ACTIVE");
        return account;
    }

    private AccountPositionResponse position(Long fundId, String fundName, String marketValue, String costAmount) {
        AccountPositionResponse position = new AccountPositionResponse();
        position.setFundId(fundId);
        position.setFundName(fundName);
        position.setMarketValue(new BigDecimal(marketValue));
        position.setCostAmount(new BigDecimal(costAmount));
        return position;
    }

    private PortfolioProductDetailResponse product(String riskLevel, PortfolioHoldingResponse... holdings) {
        PortfolioProductDetailResponse product = new PortfolioProductDetailResponse();
        product.setProductId(21L);
        product.setProductName("稳健组合");
        product.setRiskLevel(riskLevel);
        product.setHoldings(List.of(holdings));
        return product;
    }

    private PortfolioHoldingResponse holding(Long fundId, String fundType, Integer riskLevel) {
        PortfolioHoldingResponse holding = new PortfolioHoldingResponse();
        holding.setFundId(fundId);
        holding.setFundName("基金" + fundId);
        holding.setFundType(fundType);
        holding.setRiskLevel(riskLevel);
        return holding;
    }

    private PageResult<WealthAccountAsset> assetPage(String totalAsset, String availableAmount, String marketValue) {
        WealthAccountAsset asset = new WealthAccountAsset();
        asset.setAssetDate(LocalDate.now());
        asset.setTotalAsset(new BigDecimal(totalAsset));
        asset.setAvailableAmount(new BigDecimal(availableAmount));
        asset.setMarketValue(new BigDecimal(marketValue));
        return PageResult.<WealthAccountAsset>builder()
                .records(List.of(asset))
                .total(1)
                .pageNo(1)
                .pageSize(1)
                .build();
    }

    private PageResult<WealthAccountAsset> emptyAssetPage() {
        return PageResult.<WealthAccountAsset>builder()
                .records(List.of())
                .total(0)
                .pageNo(1)
                .pageSize(1)
                .build();
    }

    private boolean hasWarning(PortfolioDiagnosisResponse response, String code) {
        return response.getWarnings().stream().map(PortfolioDiagnosisWarning::getCode).anyMatch(code::equals);
    }
}
