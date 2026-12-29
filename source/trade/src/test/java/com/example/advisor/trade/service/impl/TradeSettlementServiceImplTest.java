package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.client.mapper.ClientMessageMapper;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.dto.SettlementConfirmItemRequest;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorHandlingTaskMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.PositionChangeLogMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.AccountLedgerService;
import com.example.advisor.trade.service.ErrorHandlingService;
import com.example.advisor.trade.support.LedgerTraceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeSettlementServiceImplTest {
    @org.mockito.Mock private ExecutionPricing executionPricing;
    @org.mockito.Mock private FundCharges fundCharges;

    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private TradeOrderItemMapper tradeOrderItemMapper;
    @Mock
    private DeliveryOrderMapper deliveryOrderMapper;
    @Mock
    private ErrorHandlingTaskMapper errorHandlingTaskMapper;
    @Mock
    private ErrorTradeRecordMapper errorTradeRecordMapper;
    @Mock
    private AccountRebalanceMapper accountRebalanceMapper;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private AccountPositionMapper accountPositionMapper;
    @Mock
    private PositionChangeLogMapper positionChangeLogMapper;
    @Mock
    private FundMapper fundMapper;
    @Mock
    private FundNavMapper fundNavMapper;
    @Mock
    private PortfolioProductRuleMapper portfolioProductRuleMapper;
    @Mock
    private AccountLedgerService accountLedgerService;
    @Mock
    private RebalanceTaskMapper rebalanceTaskMapper;
    @Mock
    private ErrorHandlingService errorHandlingService;
    @Mock
    private ClientMessageMapper clientMessageMapper;
    @Mock
    private TradeParentStatusAggregator parentStatusAggregator;

    @Mock private com.example.advisor.trade.support.BusinessNoAllocator numbers;

    @Mock private RetryOrderLifecycle retries;
    @Mock private RetryClientPosting retryClients;
    @org.mockito.Mock private com.example.advisor.trade.service.impl.TradeFunding fundingSupport;
    @InjectMocks
    private TradeSettlementServiceImpl tradeSettlementService;

    @BeforeEach
    void setUpLedgerTraceMocks() {
        AtomicLong deliveryIdSequence = new AtomicLong(10000L);
        AtomicLong flowIdSequence = new AtomicLong(20000L);
        lenient().when(deliveryOrderMapper.insert(any(DeliveryOrder.class))).thenAnswer(invocation -> {
            DeliveryOrder delivery = invocation.getArgument(0);
            if (delivery.getId() == null) {
                delivery.setId(deliveryIdSequence.getAndIncrement());
            }
            return 1;
        });
        lenient().when(wealthAccountMapper.updateById(any(WealthAccount.class))).thenReturn(1);
        lenient().when(accountPositionMapper.insert(any(AccountPosition.class))).thenReturn(1);
        lenient().when(accountPositionMapper.updateById(any(AccountPosition.class))).thenReturn(1);
        lenient().when(tradeOrderMapper.updateById(any(TradeOrder.class))).thenReturn(1);
        lenient().when(tradeOrderItemMapper.updateById(any(TradeOrderItem.class))).thenReturn(1);
        lenient().when(positionChangeLogMapper.insert(any(PositionChangeLog.class))).thenReturn(1);
        lenient().when(accountLedgerService.createTransactionFlow(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            TransactionFlow flow = new TransactionFlow();
            flow.setId(flowIdSequence.getAndIncrement());
            flow.setFlowType(invocation.getArgument(4));
            flow.setAmount(invocation.getArgument(5));
            return flow;
        });
        lenient().when(accountLedgerService.createFeeDetail(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any())).thenReturn(new FeeDetail());
    }

    private WealthAccount acceptedPurchase(String charged) {
        TradeOrder order = buildOrder(1L, "BUY", "SUBMITTED");
        order.setSourceType("CLIENT_PURCHASE");
        order.setClientAmount(new BigDecimal("1000.00"));
        order.setClientFeeRate(new BigDecimal("0.001"));
        order.setClientFee(new BigDecimal("1.00"));
        WealthAccount account = buildAccount("8999.00", "1000.00", "9999.00");
        when(tradeOrderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(buildItem(11L, 1L, "BUY", "1000.00", "500.00")));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountMapper.lockById(200L)).thenReturn(account);
        lenient().when(tradeOrderMapper.reservedPrincipal(1L, 200L)).thenReturn(new BigDecimal("1000"));
        when(tradeOrderMapper.collectedPurchaseFee(1L, 200L)).thenReturn(new BigDecimal(charged));
        return account;
    }

    @Test
    void acceptedPurchaseOnlyConsumesFrozenPrincipal() {
        WealthAccount account = acceptedPurchase("1.00");
        when(wealthAccountMapper.updateById(account)).thenReturn(1);
        tradeSettlementService.confirmSettlement(successRequest(1L));
        assertEquals(new BigDecimal("8999.00"), account.getAvailableCash());
        assertEquals(0, account.getFrozenAmount().signum());
        assertEquals(new BigDecimal("9999.00"), account.getTotalAsset());
        verify(accountLedgerService, never()).recordClientFee(any(),any(),any(),any(),any(),any(),any(),any(),any());
        verify(accountLedgerService).createTransactionFlow(any(),eq(200L),eq(10L),eq(100L),eq("BUY_CONFIRM"),
                eq(BigDecimal.ZERO),eq(account.getAvailableCash()),eq(account.getAvailableCash()),any());
    }

    @Test
    void inconsistentPurchaseDebitBlocksSettlement() {
        acceptedPurchase("2.00");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> tradeSettlementService.confirmSettlement(successRequest(1L)));
        assertEquals(409, ex.getCode());
        verify(wealthAccountMapper, never()).updateById(any(WealthAccount.class));
    }

    @Test
    void confirmBuySuccessCreatesPositionAndLedgerRecords() {
        TradeOrder order = buildOrder(1L, "BUY", "SUBMITTED");
        TradeOrderItem item = buildItem(11L, 1L, "BUY", "100.00", null);
        WealthAccount account = buildAccount("900.00", "100.00", "1000.00");
        Fund fund = buildFund("2.00");
        PortfolioProductRule rule = buildRule("0.0100");

        when(tradeOrderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountMapper.lockById(200L)).thenReturn(account);
        when(fundMapper.selectById(300L)).thenReturn(fund);
        when(accountPositionMapper.selectOne(any())).thenReturn(null);
        when(portfolioProductRuleMapper.selectOne(any())).thenReturn(rule);

        tradeSettlementService.confirmSettlement(successRequest(1L));

        ArgumentCaptor<AccountPosition> positionCaptor = ArgumentCaptor.forClass(AccountPosition.class);
        verify(accountPositionMapper).insert(positionCaptor.capture());
        assertEquals(new BigDecimal("50.000000"), positionCaptor.getValue().getShareAmount());
        assertEquals(new BigDecimal("100.00"), positionCaptor.getValue().getMarketValue());

        ArgumentCaptor<WealthAccount> accountCaptor = ArgumentCaptor.forClass(WealthAccount.class);
        verify(wealthAccountMapper).updateById(accountCaptor.capture());
        assertEquals(new BigDecimal("899.000000"), accountCaptor.getValue().getAvailableCash());
        assertEquals(new BigDecimal("0.00"), accountCaptor.getValue().getFrozenAmount());
        assertEquals(new BigDecimal("999.000000"), accountCaptor.getValue().getTotalAsset());

        ArgumentCaptor<PositionChangeLog> positionLogCaptor = ArgumentCaptor.forClass(PositionChangeLog.class);
        verify(positionChangeLogMapper).insert(positionLogCaptor.capture());
        assertEquals(1L, positionLogCaptor.getValue().getTradeOrderId());
        assertEquals(200L, positionLogCaptor.getValue().getWealthAccountId());
        assertEquals(300L, positionLogCaptor.getValue().getFundId());
        assertEquals(new BigDecimal("50.000000"), positionLogCaptor.getValue().getChangeQuantity());
        assertEquals("BUY_SETTLEMENT", positionLogCaptor.getValue().getChangeType());

        verify(accountLedgerService).createFeeDetail(any(LedgerTraceContext.class), eq(200L), eq(100L), any(Long.class),
                eq(new BigDecimal("1.000000")), eq(new BigDecimal("0.0100")), eq("TRANSACTION_FEE"), any());
        verify(accountLedgerService).createIncomeDetail(eq(200L), eq(100L), eq(null), eq(BigDecimal.ZERO),
                eq("SETTLEMENT_INCOME"));
        verify(accountLedgerService).createTransactionFlow(any(LedgerTraceContext.class), eq(200L), eq(10L), eq(100L), eq("BUY_CONFIRM"),
                eq(BigDecimal.ZERO), eq(new BigDecimal("900.00")), eq(new BigDecimal("900.00")), any());
        verify(accountLedgerService).createTransactionFlow(any(LedgerTraceContext.class), eq(200L), eq(10L), eq(100L), eq("FEE"),
                eq(new BigDecimal("-1.000000")), eq(new BigDecimal("900.00")), eq(new BigDecimal("899.000000")), any());
        verify(accountLedgerService).createAssetSnapshot(200L);

        ArgumentCaptor<TradeOrder> orderCaptor = ArgumentCaptor.forClass(TradeOrder.class);
        verify(tradeOrderMapper).updateById(orderCaptor.capture());
        assertEquals("CONFIRMED", orderCaptor.getValue().getStatus());
    }

    @Test
    void confirmSuccessIsIdempotentWhenDeliveryAlreadySucceeded() {
        TradeOrder order = buildOrder(2L, "BUY", "CONFIRMED");
        TradeOrderItem item = buildItem(22L, 2L, "BUY", "100.00", "50.00");
        DeliveryOrder delivery = buildDelivery(66L, 2L, 22L, "SUCCESS", "100", "50");
        delivery.setWealthAccountId(200L);
        delivery.setFundId(300L);
        delivery.setDirection("BUY");

        when(tradeOrderMapper.selectByIdForUpdate(2L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of(delivery));

        tradeSettlementService.confirmSettlement(successRequest(2L));

        verify(deliveryOrderMapper, never()).batchInsert(any());
        verify(accountPositionMapper, never()).insert(any(AccountPosition.class));
        verify(accountPositionMapper, never()).updateById(any(AccountPosition.class));
        verify(wealthAccountMapper, never()).updateById(any(WealthAccount.class));
        verify(accountLedgerService, never()).createAssetSnapshot(any());
        verify(accountLedgerService, never()).createTransactionFlow(any(), any(), any(), any(), any(), any(), any(), any());
        verify(accountLedgerService, never()).createTransactionFlow(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any(), any());
    }

    @Test
    void confirmRedeemSuccessReducesPositionAndUpdatesCash() {
        TradeOrder order = buildOrder(3L, "REDEEM", "SUBMITTED");
        TradeOrderItem item = buildItem(33L, 3L, "SELL", "40.00", "20.000000");
        WealthAccount account = buildAccount("100.00", "0.00", "500.00");
        AccountPosition position = new AccountPosition();
        position.setId(44L);
        position.setWealthAccountId(200L);
        position.setFundId(300L);
        position.setShareAmount(new BigDecimal("100.000000"));
        position.setMarketValue(new BigDecimal("200.00"));
        position.setCostAmount(new BigDecimal("200.00"));
        PortfolioProductRule rule = buildRule("0.0100");

        when(tradeOrderMapper.selectByIdForUpdate(3L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountMapper.lockById(200L)).thenReturn(account);
        when(accountPositionMapper.selectOne(any())).thenReturn(position);
        when(portfolioProductRuleMapper.selectOne(any())).thenReturn(rule);

        when(fundingSupport.defer(any(), any(), any(), any(), any())).thenAnswer(call -> call.getArgument(3));
        tradeSettlementService.confirmSettlement(successRequest(3L));

        ArgumentCaptor<AccountPosition> positionCaptor = ArgumentCaptor.forClass(AccountPosition.class);
        verify(accountPositionMapper).updateById(positionCaptor.capture());
        assertEquals(new BigDecimal("80.000000"), positionCaptor.getValue().getShareAmount());
        assertEquals(new BigDecimal("160.00"), positionCaptor.getValue().getMarketValue());
        assertEquals(new BigDecimal("160.000000"), positionCaptor.getValue().getCostAmount());

        ArgumentCaptor<WealthAccount> accountCaptor = ArgumentCaptor.forClass(WealthAccount.class);
        verify(wealthAccountMapper).updateById(accountCaptor.capture());
        assertEquals(new BigDecimal("139.600000"), accountCaptor.getValue().getAvailableCash());
        assertEquals(new BigDecimal("499.600000"), accountCaptor.getValue().getTotalAsset());
        ArgumentCaptor<PositionChangeLog> positionLogCaptor = ArgumentCaptor.forClass(PositionChangeLog.class);
        verify(positionChangeLogMapper).insert(positionLogCaptor.capture());
        assertEquals(new BigDecimal("-20.000000"), positionLogCaptor.getValue().getChangeQuantity());
        assertEquals("REDEEM_SETTLEMENT", positionLogCaptor.getValue().getChangeType());

        verify(accountLedgerService).createTransactionFlow(any(LedgerTraceContext.class), eq(200L), eq(10L), eq(100L), eq("REDEEM_CONFIRM"),
                eq(new BigDecimal("40.00")), eq(new BigDecimal("100.00")), eq(new BigDecimal("140.00")), any());
    }

    @Test
    void confirmFailedDoesNotUpdatePositionOrLedger() {
        TradeOrder order = buildOrder(4L, "BUY", "SUBMITTED");
        TradeOrderItem item = buildItem(44L, 4L, "BUY", "100.00", "50.00");
        SettlementConfirmRequest request = new SettlementConfirmRequest();
        request.setOrderId(4L);
        request.setResult("FAILED");
        request.setErrorCode("MOCK_FAILED");
        request.setErrorReason("manual failure");

        when(tradeOrderMapper.selectByIdForUpdate(4L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());

        tradeSettlementService.confirmSettlement(request);

        verify(accountPositionMapper, never()).insert(any(AccountPosition.class));
        verify(accountPositionMapper, never()).updateById(any(AccountPosition.class));
        verify(wealthAccountMapper, never()).updateById(any(WealthAccount.class));
        verify(accountLedgerService, never()).createAssetSnapshot(any());
        verify(accountLedgerService, never()).createFeeDetail(any(Long.class), any(Long.class), any(Long.class),
                any(Long.class), any(), any(BigDecimal.class), any(BigDecimal.class), any(String.class), any(String.class));
        verify(accountLedgerService, never()).createTransactionFlow(any(Long.class), any(Long.class), any(Long.class),
                eq("FEE"), any(BigDecimal.class), any(BigDecimal.class), any(BigDecimal.class), any(String.class));
        verify(accountLedgerService, never()).createFeeDetail(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any());
        verify(accountLedgerService, never()).createTransactionFlow(any(LedgerTraceContext.class), any(), any(), any(),
                eq("FEE"), any(), any(), any(), any());

        ArgumentCaptor<TradeOrder> orderCaptor = ArgumentCaptor.forClass(TradeOrder.class);
        verify(tradeOrderMapper).updateById(orderCaptor.capture());
        assertEquals("FAILED", orderCaptor.getValue().getStatus());
    }

    @Test
    void partialSuccessWithoutItemDetailsThrowsBusinessException() {
        TradeOrder order = buildOrder(6L, "BUY", "SUBMITTED");
        TradeOrderItem item = buildItem(66L, 6L, "BUY", "10000.00", null);
        SettlementConfirmRequest request = new SettlementConfirmRequest();
        request.setOrderId(6L);
        request.setResult("PARTIAL_SUCCESS");

        when(tradeOrderMapper.selectByIdForUpdate(6L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());

        BusinessException exception = assertThrows(BusinessException.class,
                () -> tradeSettlementService.confirmSettlement(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void partialSuccessSettlesOnlyConfirmedAmount() {
        TradeOrder order = buildOrder(7L, "BUY", "SUBMITTED");
        TradeOrderItem item = buildItem(77L, 7L, "BUY", "10000.00", null);
        WealthAccount account = buildAccount("20000.00", "10000.00", "30000.00");
        Fund fund = buildFund("2.00");
        PortfolioProductRule rule = buildRule("0.0000");

        SettlementConfirmItemRequest itemResult = new SettlementConfirmItemRequest();
        itemResult.setOrderItemId(77L);
        itemResult.setResult("PARTIAL_SUCCESS");
        itemResult.setConfirmedAmount(new BigDecimal("6000.00"));
        itemResult.setErrorReason("剩余份额失败");

        SettlementConfirmRequest request = new SettlementConfirmRequest();
        request.setOrderId(7L);
        request.setResult("PARTIAL_SUCCESS");
        request.setItems(List.of(itemResult));

        when(tradeOrderMapper.selectByIdForUpdate(7L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountMapper.lockById(200L)).thenReturn(account);
        when(fundMapper.selectById(300L)).thenReturn(fund);
        when(accountPositionMapper.selectOne(any())).thenReturn(null);
        when(portfolioProductRuleMapper.selectOne(any())).thenReturn(rule);

        tradeSettlementService.confirmSettlement(request);

        ArgumentCaptor<AccountPosition> positionCaptor = ArgumentCaptor.forClass(AccountPosition.class);
        verify(accountPositionMapper).insert(positionCaptor.capture());
        assertEquals(new BigDecimal("6000.00"), positionCaptor.getValue().getMarketValue());
        assertEquals(new BigDecimal("3000.000000"), positionCaptor.getValue().getShareAmount());

        ArgumentCaptor<TradeOrder> orderCaptor = ArgumentCaptor.forClass(TradeOrder.class);
        verify(tradeOrderMapper).updateById(orderCaptor.capture());
        assertEquals("PARTIAL_CONFIRMED", orderCaptor.getValue().getStatus());
        verify(errorHandlingService).createRecordForFailedSettlement(any(TradeOrder.class), any(DeliveryOrder.class));
        verify(accountLedgerService, never()).createFeeDetail(any(Long.class), any(Long.class), any(Long.class),
                any(Long.class), any(), any(BigDecimal.class), any(BigDecimal.class), any(String.class), any(String.class));
        verify(accountLedgerService, never()).createTransactionFlow(any(Long.class), any(Long.class), any(Long.class),
                eq("FEE"), any(BigDecimal.class), any(BigDecimal.class), any(BigDecimal.class), any(String.class));
        verify(accountLedgerService, never()).createFeeDetail(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any());
        verify(accountLedgerService, never()).createTransactionFlow(any(LedgerTraceContext.class), any(), any(), any(),
                eq("FEE"), any(), any(), any(), any());
    }

    @Test
    void errorRetrySettlementWithinOriginalFailureLimitIsAllowed() {
        TradeOrder order = buildOrder(8L, "ERROR_RETRY", "SUBMITTED");
        order.setOriginalDeliveryId(1000L);
        order.setErrorRecordId(2000L);
        TradeOrderItem item = buildItem(88L, 8L, "BUY", "40.00", "20.000000");
        WealthAccount account = buildAccount("900.00", "100.00", "1000.00");
        PortfolioProductRule rule = buildRule("0.0000");

        mockRetry(order, item, 30);
        when(fundCharges.settle(eq(order),any(DeliveryOrder.class),any(BigDecimal.class)))
                .thenReturn(FundCharges.charge(new BigDecimal("40.00"),BigDecimal.ZERO,"免收"));
        when(wealthAccountMapper.lockById(200L)).thenReturn(account);
        when(accountPositionMapper.selectOne(any())).thenReturn(null);
        when(portfolioProductRuleMapper.selectOne(any())).thenReturn(rule);

        tradeSettlementService.confirmSettlement(successRequest(8L));

        verify(deliveryOrderMapper).insert(any(DeliveryOrder.class));
        verify(accountPositionMapper).insert(any(AccountPosition.class));
        verify(wealthAccountMapper).updateById(any(WealthAccount.class));
    }

    @Test
    void errorRetrySettlementExceedingOriginalFailureLimitIsRejectedBeforePosting() {
        TradeOrder order = buildOrder(10L, "ERROR_RETRY", "SUBMITTED");
        order.setOriginalDeliveryId(1000L);
        order.setErrorRecordId(2000L);
        TradeOrderItem item = buildItem(101L, 10L, "BUY", "40.00", "20.000000");
        mockRetry(order, item, 70);
        BusinessException exception = assertThrows(BusinessException.class,
                () -> tradeSettlementService.confirmSettlement(successRequest(10L)));

        assertEquals(400, exception.getCode());
        verify(deliveryOrderMapper, never()).insert(any(DeliveryOrder.class));
        verify(tradeOrderItemMapper, never()).updateById(any(TradeOrderItem.class));
        verify(accountPositionMapper, never()).insert(any(AccountPosition.class));
        verify(wealthAccountMapper, never()).updateById(any(WealthAccount.class));
        verify(accountLedgerService, never()).createTransactionFlow(any(), any(), any(), any(), any(), any(), any(), any());
        verify(accountLedgerService, never()).createTransactionFlow(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any(), any());
    }

    @Test
    void confirmRedeemThrowsWhenPositionShareIsInsufficient() {
        TradeOrder order = buildOrder(5L, "REDEEM", "SUBMITTED");
        TradeOrderItem item = buildItem(55L, 5L, "SELL", "40.00", "20.000000");
        WealthAccount account = buildAccount("100.00", "0.00", "500.00");
        AccountPosition position = new AccountPosition();
        position.setId(66L);
        position.setWealthAccountId(200L);
        position.setFundId(300L);
        position.setShareAmount(new BigDecimal("10.000000"));
        position.setMarketValue(new BigDecimal("20.00"));
        position.setCostAmount(new BigDecimal("20.00"));

        when(tradeOrderMapper.selectByIdForUpdate(5L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountMapper.lockById(200L)).thenReturn(account);
        when(accountPositionMapper.selectOne(any())).thenReturn(position);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> tradeSettlementService.confirmSettlement(successRequest(5L)));

        assertEquals(400, exception.getCode());
        verify(accountPositionMapper, never()).updateById(any(AccountPosition.class));
        verify(wealthAccountMapper, never()).updateById(any(WealthAccount.class));
        verify(accountLedgerService, never()).createTransactionFlow(any(), any(), any(), any(), any(), any(), any(), any());
        verify(accountLedgerService, never()).createTransactionFlow(any(LedgerTraceContext.class), any(), any(), any(),
                any(), any(), any(), any(), any());
    }

    @Test
    void anotherOrdersFrozenFundsMustNotBeUsed() {
        acceptedPurchase("1.00");
        when(tradeOrderMapper.reservedPrincipal(1L, 200L)).thenReturn(BigDecimal.ZERO);
        assertEquals(409, assertThrows(BusinessException.class,
                () -> tradeSettlementService.confirmSettlement(successRequest(1L))).getCode());
        verify(wealthAccountMapper, never()).updateById(any(WealthAccount.class));
    }

    @Test
    void rejectInvalidRowsBeforeWritingAnything() {
        TradeOrder order = buildOrder(7L, "REBALANCE", "SUBMITTED");
        TradeOrderItem item = buildItem(77L, 7L, "BUY", "1000", "500");
        when(tradeOrderMapper.selectByIdForUpdate(7L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(deliveryOrderMapper.selectList(any())).thenReturn(List.of());
        SettlementConfirmRequest request = successRequest(7L);
        request.setItems(List.of());
        assertThrows(BusinessException.class, () -> tradeSettlementService.confirmSettlement(request));
        var row = new SettlementConfirmItemRequest();
        row.setOrderItemId(77L);
        row.setResult("SUCCESS");
        request.setItems(List.of(row));
        for (String amount : List.of("0", "-1", "999", "1001")) {
            row.setConfirmedAmount(new BigDecimal(amount));
            assertThrows(BusinessException.class, () -> tradeSettlementService.confirmSettlement(request));
        }
        request.setResult("PARTIAL_SUCCESS");
        row.setResult("PARTIAL_SUCCESS");
        row.setConfirmedAmount(new BigDecimal("600"));
        assertThrows(BusinessException.class, () -> tradeSettlementService.confirmSettlement(request));
        row.setErrorReason("申购限额");
        row.setConfirmedShare(new BigDecimal("501"));
        assertThrows(BusinessException.class, () -> tradeSettlementService.confirmSettlement(request));
        verify(deliveryOrderMapper, never()).insert(any(DeliveryOrder.class));
        verify(wealthAccountMapper, never()).lockById(any());
    }

    private SettlementConfirmRequest successRequest(Long orderId) {
        SettlementConfirmRequest request = new SettlementConfirmRequest();
        request.setOrderId(orderId);
        request.setResult("SUCCESS");
        return request;
    }

    private TradeOrder buildOrder(Long id, String orderType, String status) {
        TradeOrder order = new TradeOrder();
        order.setId(id);
        order.setProductId(100L);
        order.setWealthAccountId(200L);
        order.setOrderType(orderType);
        order.setStatus(status);
        return order;
    }

    private TradeOrderItem buildItem(Long id, Long orderId, String direction, String amount, String share) {
        TradeOrderItem item = new TradeOrderItem();
        item.setId(id);
        item.setOrderId(orderId);
        item.setFundId(300L);
        item.setDirection(direction);
        item.setAmount(new BigDecimal(amount));
        if (share != null) {
            item.setShareAmount(new BigDecimal(share));
        }
        item.setStatus("SUBMITTED");
        return item;
    }

    private DeliveryOrder buildDelivery(Long id, Long orderId, Long itemId, String result, String amount, String share) {
        DeliveryOrder delivery = new DeliveryOrder();
        delivery.setId(id);
        delivery.setOrderId(orderId);
        delivery.setOrderItemId(itemId);
        delivery.setResult(result);
        if (amount != null) {
            delivery.setConfirmedAmount(new BigDecimal(amount));
        }
        if (share != null) {
            delivery.setConfirmedShare(new BigDecimal(share));
        }
        return delivery;
    }

    private WealthAccount buildAccount(String availableCash, String frozenAmount, String totalAsset) {
        WealthAccount account = new WealthAccount();
        account.setId(200L);
        account.setCustomerId(10L);
        account.setProductId(100L);
        account.setAvailableCash(new BigDecimal(availableCash));
        account.setFrozenAmount(new BigDecimal(frozenAmount));
        account.setTotalAsset(new BigDecimal(totalAsset));
        return account;
    }

    private Fund buildFund(String latestNav) {
        Fund fund = new Fund();
        fund.setId(300L);
        fund.setLatestNav(new BigDecimal(latestNav));
        return fund;
    }

    private PortfolioProductRule buildRule(String feeRule) {
        PortfolioProductRule rule = new PortfolioProductRule();
        rule.setProductId(100L);
        rule.setStatus("ACTIVE");
        rule.setFeeRule(feeRule);
        return rule;
    }

    private void mockRetry(TradeOrder order, TradeOrderItem item, int earlier) {
        var err = new com.example.advisor.trade.entity.ErrorTradeRecord();
        err.setId(2000L); err.setRetryOrderId(order.getId()); err.setHandleStatus("RESUBMITTED");
        err.setFailedAmount(new BigDecimal("100"));
        var original = new com.example.advisor.trade.dto.RetrySummary();
        original.setOriginalAmount(err.getFailedAmount()); original.setFirstAmount(BigDecimal.ZERO);
        original.setFailedAmount(err.getFailedAmount());
        var prior = new com.example.advisor.trade.dto.RetrySummary.Attempt();
        prior.setLinked(true); prior.setDeliveryId(201L); prior.setOrderId(9L); prior.setStatus("CONFIRMED"); prior.setResult("SUCCESS");
        prior.setApplyAmount(BigDecimal.valueOf(earlier)); prior.setConfirmedAmount(prior.getApplyAmount());
        prior.setConfirmedShare(BigDecimal.valueOf(earlier/2));
        var current = new com.example.advisor.trade.dto.RetrySummary.Attempt();
        current.setLinked(true); current.setOrderId(order.getId()); current.setStatus("SUBMITTED");
        current.setDeliveryId(202L); current.setResult("PENDING"); current.setApplyAmount(item.getAmount());
        when(tradeOrderMapper.selectById(order.getId())).thenReturn(order);
        when(tradeOrderMapper.selectByIdForUpdate(order.getId())).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(retries.lockSource(order)).thenReturn(err);
        when(errorTradeRecordMapper.originalEvidence(err.getId())).thenReturn(original);
        when(errorTradeRecordMapper.retryEvidence(err.getId())).thenReturn(List.of(prior,current));
    }
}
