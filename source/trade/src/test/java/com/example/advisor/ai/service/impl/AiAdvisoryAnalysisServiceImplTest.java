package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.dto.MarketAnalysisResult;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioRiskSummary;
import com.example.advisor.ai.dto.RiskAssessmentResult;
import com.example.advisor.ai.dto.StrategyAdviceResult;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.ai.support.AiAdvisoryCalculator;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundHoldingMapper;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.fund.mapper.FundReturnMapper;
import com.example.advisor.fund.mapper.FundRiskMetricMapper;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.suitability.support.RiskLevelComparator;
import com.example.advisor.trade.service.WealthAccountService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiAdvisoryAnalysisServiceImplTest {

    @Mock
    private FundMapper fundMapper;
    @Mock
    private FundCompanyMapper fundCompanyMapper;
    @Mock
    private FundManagerMapper fundManagerMapper;
    @Mock
    private FundNavMapper fundNavMapper;
    @Mock
    private FundReturnMapper fundReturnMapper;
    @Mock
    private FundRiskMetricMapper fundRiskMetricMapper;
    @Mock
    private FundHoldingMapper fundHoldingMapper;
    @Mock
    private AiRiskContextService riskContextService;
    @Mock
    private WealthAccountService wealthAccountService;
    @Mock
    private PortfolioProductService portfolioProductService;
    @Mock
    private PortfolioDiagnosisService portfolioDiagnosisService;

    private AiAdvisoryAnalysisServiceImpl service;
    private final AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();

    @BeforeEach
    void setUp() {
        service = new AiAdvisoryAnalysisServiceImpl(
                fundMapper,
                fundCompanyMapper,
                fundManagerMapper,
                fundNavMapper,
                fundReturnMapper,
                fundRiskMetricMapper,
                fundHoldingMapper,
                riskContextService,
                wealthAccountService,
                portfolioProductService,
                portfolioDiagnosisService,
                new AiAdvisoryCalculator(new RiskLevelComparator()));
        lenient().when(riskContextService.latestFormalValid(any())).thenReturn(Optional.empty());
    }

    @Test
    void fundDiagnosisRequiresExplicitFundCode() {
        AiChatRequest request = new AiChatRequest();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.analyze(AiChatScene.FUND_DIAGNOSIS, client, request));

        assertEquals(400, ex.getCode());
        verifyNoInteractions(fundMapper, fundReturnMapper, fundNavMapper);
    }

    @Test
    void marketAnalysisDoesNotTreatMissingReturnsAsZero() {
        when(fundMapper.selectList(any())).thenReturn(List.of(
                fund(1L, "F001", "基金1", "BOND"),
                fund(2L, "F002", "基金2", "BOND"),
                fund(3L, "F003", "基金3", "EQUITY"),
                fund(4L, "F004", "基金4", "EQUITY"),
                fund(5L, "F005", "基金5", "MONEY")));
        FundReturn onlyReturn = new FundReturn();
        onlyReturn.setFundId(1L);
        onlyReturn.setReturnDate(LocalDate.now());
        onlyReturn.setReturn1m(new BigDecimal("10.000000"));
        when(fundReturnMapper.selectList(any())).thenReturn(List.of(onlyReturn));
        when(fundRiskMetricMapper.selectList(any())).thenReturn(List.of());
        when(fundNavMapper.selectOne(any())).thenReturn(null);

        AdvisorySceneAnalysis analysis = service.analyze(AiChatScene.MARKET_ANALYSIS, client, new AiChatRequest());
        MarketAnalysisResult result = (MarketAnalysisResult) analysis.payload();

        assertEquals(new BigDecimal("10.000000"), result.getReturn1mMedian());
        assertTrue(result.getDataQualityWarnings().stream().anyMatch(item -> item.contains("未将缺失值按 0 处理")));
    }

    @Test
    void strategyWithoutValidRiskAssessmentDoesNotGenerateRangesOrLoadPortfolio() {
        when(riskContextService.latestFormalValid(88L)).thenReturn(Optional.empty());

        StrategyAdviceResult result = (StrategyAdviceResult) service
                .analyze(AiChatScene.STRATEGY_ADVICE, client, new AiChatRequest())
                .payload();

        assertEquals("NEEDS_RISK_ASSESSMENT", result.getStatus());
        assertTrue(result.getTargetRanges().isEmpty());
        verifyNoInteractions(portfolioDiagnosisService, wealthAccountService, portfolioProductService);
    }

    @Test
    void riskAssessmentKeepsOfficialRiskLevelWhenPortfolioRiskIsHigher() {
        when(riskContextService.latestFormalValid(88L)).thenReturn(Optional.of(validContext("C3")));
        PortfolioDiagnosisResponse diagnosis = new PortfolioDiagnosisResponse();
        PortfolioRiskSummary riskSummary = new PortfolioRiskSummary();
        riskSummary.setCustomerRiskLevel("C3");
        riskSummary.setPortfolioRiskLevel("R5");
        diagnosis.setRiskSummary(riskSummary);
        diagnosis.getAccountSummary().setTotalAsset(new BigDecimal("100000.00"));
        diagnosis.getAccountSummary().setAvailableCash(new BigDecimal("10000.00"));
        when(portfolioDiagnosisService.diagnose(client)).thenReturn(diagnosis);
        when(wealthAccountService.listByCustomer(88L)).thenReturn(List.of());

        RiskAssessmentResult result = (RiskAssessmentResult) service
                .analyze(AiChatScene.RISK_ASSESSMENT, client, new AiChatRequest())
                .payload();

        assertEquals("C3", result.getOfficialRiskLevel());
        assertEquals("R5", result.getPortfolioRiskLevel());
        assertEquals("MISMATCHED", result.getMatchResult());
    }

    private Fund fund(Long id, String code, String name, String type) {
        Fund fund = new Fund();
        fund.setId(id);
        fund.setFundCode(code);
        fund.setFundName(name);
        fund.setFundType(type);
        return fund;
    }

    private AiRiskContext validContext(String riskLevel) {
        AiRiskContext context = new AiRiskContext();
        context.setAssessmentId(202L);
        context.setRiskLevel(riskLevel);
        context.setRiskLevelLabel(riskLevel);
        context.setStatus("VALID");
        context.setAssessedAt(LocalDateTime.now());
        context.setValidUntil(LocalDateTime.now().plusDays(30));
        context.setTotalScore(new BigDecimal("68.00"));
        context.setValid(true);
        return context;
    }
}
