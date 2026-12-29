package com.example.advisor.client.service.impl;

import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientOrderDetailResponse;
import com.example.advisor.client.dto.ClientOrderQueryRequest;
import com.example.advisor.client.dto.ClientOrderSummaryResponse;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.TradeOrderItemResponse;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientOrderServiceImplTest {

    @Mock
    private ClientIdentityResolver clientIdentityResolver;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private TradeOrderItemMapper tradeOrderItemMapper;
    @Mock
    private DeliveryOrderMapper deliveryOrderMapper;
    @Mock
    private FeeDetailMapper feeDetailMapper;
    @Mock
    private PortfolioProductMapper productMapper;
    @Mock
    private FundMapper fundMapper;

    @Mock private com.example.advisor.trade.service.impl.TradeCalendar calendar;
    @org.mockito.Mock private com.example.advisor.trade.service.impl.TradeFunding fundingSupport;
    @InjectMocks
    private ClientOrderServiceImpl clientOrderService;

    @Test
    void summaryCountsProcessingConfirmedAndAbnormalVisibleOrders() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of(account(8L, false)));
        when(productMapper.selectById(21L)).thenReturn(product());
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(
                order(1L, "CREATED"),
                order(2L, "CONFIRMED"),
                order(3L, "FAILED"),
                order(4L, "CANCELLED")
        ));

        ClientOrderSummaryResponse response = clientOrderService.summary("auth");

        assertEquals(4, response.getTotal());
        assertEquals(1, response.getProcessing());
        assertEquals(1, response.getConfirmed());
        assertEquals(2, response.getAbnormal());
    }

    @Test
    void listUsesCustomerScopedSummaryPageAndRetainsAmounts() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        var summary = new com.example.advisor.client.dto.ClientOrderListResponse();
        summary.setOrderId(1L);
        summary.setStatus("CONFIRMED");
        summary.setOrderType("BUY");
        summary.setApplyAmount(new BigDecimal("1000.00"));
        summary.setConfirmedAmount(new BigDecimal("990.00"));
        summary.setFeeAmount(new BigDecimal("5.00"));
        ClientOrderQueryRequest request = new ClientOrderQueryRequest();
        request.setKeyword("ORDER-1");
        request.setStatus("CONFIRMED");
        request.setProductId(21L);
        request.setStartDate(LocalDate.now().minusDays(1));
        request.setEndDate(LocalDate.now().plusDays(1));

        when(tradeOrderMapper.countClientOrderSummaries(1L, request)).thenReturn(1L);
        when(tradeOrderMapper.selectClientOrderSummaryPage(1L, request, 0L, 10L)).thenReturn(List.of(summary));
        var result = clientOrderService.list("auth", request);
        assertEquals("已确认", result.getRecords().get(0).getStatusLabel());

        assertEquals(1, result.getTotal());
        assertEquals(1L, result.getRecords().get(0).getOrderId());
        assertEquals(new BigDecimal("1000.00"), result.getRecords().get(0).getApplyAmount());
        assertEquals(new BigDecimal("990.00"), result.getRecords().get(0).getConfirmedAmount());
        assertEquals(new BigDecimal("5.00"), result.getRecords().get(0).getFeeAmount());
    }

    @Test
    void detailBuildsOrderSettlementFeeTimelineAndRelatedRetryOrder() {
        TradeOrder order = order(100L, "FAILED");
        order.setRejectReason("manual reject");
        TradeOrder retry = order(101L, "SUCCESS");
        retry.setOrderType("ERROR_RETRY");
        retry.setOrderNo("RETRY-101");
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        when(tradeOrderMapper.selectById(100L)).thenReturn(order);
        when(wealthAccountMapper.selectById(8L)).thenReturn(account(8L, false));
        when(productMapper.selectById(21L)).thenReturn(product());
        when(tradeOrderItemMapper.selectOrderItemList(100L)).thenReturn(List.of(orderItem()));
        when(deliveryOrderMapper.selectOrderDeliveryList(100L)).thenReturn(List.of(delivery()));
        when(feeDetailMapper.selectList(any())).thenReturn(List.of(fee()));
        when(fundMapper.selectById(6L)).thenReturn(fund());
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(retry));

        ClientOrderDetailResponse response = clientOrderService.detail("auth", 100L);

        assertEquals(100L, response.getOverview().getOrderId());
        assertEquals("manual reject", response.getFailureReason());
        assertEquals(new BigDecimal("990.00"), response.getOverview().getConfirmedAmount());
        assertEquals(new BigDecimal("5.00"), response.getFees().get(0).getFeeAmount());
        assertEquals(new BigDecimal("2.000000"), response.getFundTrades().get(0).getConfirmedNav());
        assertEquals("nav_missing", response.getDeliveries().get(0).getFailureReason());
        assertFalse(response.getTimeline().isEmpty());
        assertEquals(101L, response.getRelatedErrorOrders().get(0).getOrderId());
    }

    @Test
    void detailRejectsOrdersFromTestAccounts() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client());
        when(tradeOrderMapper.selectById(100L)).thenReturn(order(100L, "CONFIRMED"));
        when(wealthAccountMapper.selectById(8L)).thenReturn(account(8L, true));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> clientOrderService.detail("auth", 100L));

        assertEquals(404, exception.getCode());
        assertNotNull(exception.getMessage());
    }

    private AuthenticatedClient client() {
        return AuthenticatedClient.builder()
                .userId(1001L)
                .username("client")
                .customerId(1L)
                .customerName("Client A")
                .build();
    }

    private WealthAccount account(Long accountId, boolean testData) {
        WealthAccount account = new WealthAccount();
        account.setId(accountId);
        account.setCustomerId(1L);
        account.setProductId(21L);
        account.setStatus("ACTIVE");
        account.setIsTestData(testData);
        account.setTotalAsset(new BigDecimal("100000.00"));
        return account;
    }

    private PortfolioProduct product() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(21L);
        product.setProductCode("RA2026001");
        product.setProductName("Stable Portfolio");
        product.setRiskLevel("MEDIUM");
        product.setStatus("ACTIVE");
        return product;
    }

    private TradeOrder order(Long id, String status) {
        TradeOrder order = new TradeOrder();
        order.setId(id);
        order.setOrderNo("ORDER-" + id);
        order.setOrderType("BUY");
        order.setStatus(status);
        order.setProductId(21L);
        order.setWealthAccountId(8L);
        order.setCreatedAt(LocalDateTime.now().minusHours(2));
        order.setSubmittedAt(LocalDateTime.now().minusHours(1));
        return order;
    }

    private TradeOrder dirtyOrder(Long id) {
        TradeOrder order = order(id, "CONFIRMED");
        order.setOrderNo("PLAYWRIGHT-" + id);
        return order;
    }

    private TradeOrderItemResponse orderItem() {
        TradeOrderItemResponse item = new TradeOrderItemResponse();
        item.setOrderItemId(501L);
        item.setOrderId(100L);
        item.setFundId(6L);
        item.setFundCode("F001");
        item.setFundName("Fund A");
        item.setDirection("BUY");
        item.setAmount(new BigDecimal("1000.00"));
        item.setShareAmount(new BigDecimal("500.00"));
        item.setStatus("CONFIRMED");
        return item;
    }

    private DeliveryOrderResponse delivery() {
        DeliveryOrderResponse delivery = new DeliveryOrderResponse();
        delivery.setDeliveryId(701L);
        delivery.setDeliveryNo("SETTLE-701");
        delivery.setOrderItemId(501L);
        delivery.setFundId(6L);
        delivery.setFundCode("F001");
        delivery.setFundName("Fund A");
        delivery.setConfirmedAmount(new BigDecimal("990.00"));
        delivery.setConfirmedShare(new BigDecimal("495.00"));
        delivery.setResult("FAILED");
        delivery.setErrorReason("nav_missing");
        delivery.setConfirmedAt(LocalDateTime.now());
        return delivery;
    }

    private FeeDetail fee() {
        FeeDetail fee = new FeeDetail();
        fee.setId(801L);
        fee.setFeeNo("FEE-801");
        fee.setAccountId(8L);
        fee.setProductId(21L);
        fee.setOrderId(100L);
        fee.setSettlementId(701L);
        fee.setFeeType("ADVISORY_FEE");
        fee.setFeeAmount(new BigDecimal("5.00"));
        fee.setCalculationBase(new BigDecimal("1000.00"));
        fee.setFeeRate(new BigDecimal("0.005"));
        fee.setChargeDate(LocalDate.now());
        fee.setStatus("CHARGED");
        fee.setFeeDescription("Advisory fee");
        return fee;
    }

    private Fund fund() {
        Fund fund = new Fund();
        fund.setId(6L);
        fund.setFundType("BOND");
        fund.setLatestNav(new BigDecimal("1.2345"));
        return fund;
    }
}
