package com.example.advisor.client.service.impl;

import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientFeeItemResponse;
import com.example.advisor.client.dto.ClientFeeQueryRequest;
import com.example.advisor.client.dto.ClientFeeSummaryResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientFeeServiceImplTest {

    @Mock
    private ClientIdentityResolver clientIdentityResolver;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private FeeDetailMapper feeDetailMapper;
    @Mock
    private PortfolioProductMapper productMapper;
    @Mock
    private TradeOrderMapper tradeOrderMapper;

    @InjectMocks
    private ClientFeeServiceImpl clientFeeService;

    @Test
    void listExcludesFeesFromTestAccounts() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of(account(78L, false)));
        when(feeDetailMapper.selectList(any())).thenReturn(List.of(
                fee(360L, 78L, "FEE202606150360"),
                fee(454L, 140L, "FEE202606150001")
        ));

        PageResult<ClientFeeItemResponse> result = clientFeeService.list("auth", new ClientFeeQueryRequest());

        assertEquals(1, result.getTotal());
        assertEquals(360L, result.getRecords().get(0).getFeeId());
        assertFalse(result.getRecords().stream().anyMatch(item -> Long.valueOf(454L).equals(item.getFeeId())));
    }

    @Test
    void detailRejectsFeeFromTestAccountEvenForSameCustomer() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        when(feeDetailMapper.selectById(454L)).thenReturn(fee(454L, 140L, "FEE202606150001"));
        when(wealthAccountMapper.selectById(140L)).thenReturn(account(140L, true));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> clientFeeService.detail("auth", 454L));

        assertEquals(404, exception.getCode());
    }

    @Test
    void summaryAggregatesFeesByPeriodTypeProductAndTrend() {
        FeeDetail pending = fee(360L, 78L, "FEE202606150360");
        pending.setFeeType("ADVISORY_FEE");
        pending.setStatus("PENDING");
        pending.setFeeAmount(new BigDecimal("8.88"));
        pending.setChargeDate(LocalDate.now());
        FeeDetail charged = fee(361L, 78L, "FEE202606150361");
        charged.setFeeType("REDEMPTION_FEE");
        charged.setStatus("CHARGED");
        charged.setFeeAmount(new BigDecimal("1.12"));
        charged.setChargeDate(LocalDate.now().minusMonths(2));
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of(account(78L, false)));
        when(feeDetailMapper.selectList(any())).thenReturn(List.of(pending, charged));
        when(productMapper.selectById(21L)).thenReturn(product());

        ClientFeeSummaryResponse response = clientFeeService.summary("auth");

        assertEquals(new BigDecimal("8.88"), response.getCurrentMonthFee());
        assertEquals(new BigDecimal("10.00"), response.getCurrentYearFee());
        assertEquals(new BigDecimal("10.00"), response.getTotalFee());
        assertEquals(new BigDecimal("8.88"), response.getPendingFee());
        assertEquals(2, response.getTypeAmounts().size());
        assertEquals(1, response.getProductAmounts().size());
        assertEquals(12, response.getTrends().size());
    }

    private AuthenticatedClient client() {
        return AuthenticatedClient.builder()
                .userId(1001L)
                .username("client_demo")
                .customerId(1L)
                .customerName("客户演示")
                .build();
    }

    private WealthAccount account(Long accountId, boolean testData) {
        WealthAccount account = new WealthAccount();
        account.setId(accountId);
        account.setCustomerId(1L);
        account.setProductId(21L);
        account.setIsTestData(testData);
        return account;
    }

    private FeeDetail fee(Long feeId, Long accountId, String feeNo) {
        FeeDetail fee = new FeeDetail();
        fee.setId(feeId);
        fee.setFeeNo(feeNo);
        fee.setCustomerId(1L);
        fee.setAccountId(accountId);
        fee.setProductId(21L);
        fee.setFeeType("SERVICE_FEE");
        fee.setFeeAmount(new BigDecimal("8.88"));
        fee.setFeeDate(LocalDate.now());
        fee.setStatus("CHARGED");
        return fee;
    }

    private PortfolioProduct product() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(21L);
        product.setProductName("稳健增强组合");
        return product;
    }
}
