package com.example.advisor.trade.service.impl;

import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.IncomeDetail;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.IncomeDetailMapper;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.support.LedgerTraceContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountLedgerServiceImplTest {

    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private AccountPositionMapper accountPositionMapper;
    @Mock
    private WealthAccountAssetMapper wealthAccountAssetMapper;
    @Mock
    private IncomeDetailMapper incomeDetailMapper;
    @Mock
    private FeeDetailMapper feeDetailMapper;
    @Mock
    private TransactionFlowMapper transactionFlowMapper;

    @Mock
    private com.example.advisor.trade.support.BusinessNoAllocator businessNoAllocator;

    @InjectMocks
    private AccountLedgerServiceImpl accountLedgerService;

    @Test
    void assetSnapshotCreatesNewSnapshotFromAccountAndPositions() {
        WealthAccount account = new WealthAccount();
        account.setId(20L);
        account.setTotalAsset(new BigDecimal("1000.000000"));
        account.setAvailableCash(new BigDecimal("300.000000"));
        account.setFrozenAmount(new BigDecimal("50.000000"));
        com.example.advisor.trade.entity.AccountPosition left = new com.example.advisor.trade.entity.AccountPosition();
        left.setMarketValue(new BigDecimal("400.000000"));
        com.example.advisor.trade.entity.AccountPosition right = new com.example.advisor.trade.entity.AccountPosition();
        right.setMarketValue(null);
        when(wealthAccountMapper.selectById(20L)).thenReturn(account);
        when(accountPositionMapper.selectList(any())).thenReturn(List.of(left, right));
        when(wealthAccountAssetMapper.insert(any(WealthAccountAsset.class))).thenReturn(1);
        when(wealthAccountAssetMapper.selectOne(any())).thenReturn(null);

        accountLedgerService.createAssetSnapshot(20L);

        ArgumentCaptor<WealthAccountAsset> captor = ArgumentCaptor.forClass(WealthAccountAsset.class);
        verify(wealthAccountAssetMapper).insert(captor.capture());
        WealthAccountAsset snapshot = captor.getValue();
        assertEquals(20L, snapshot.getAccountId());
        assertEquals(new BigDecimal("1000.000000"), snapshot.getTotalAsset());
        assertEquals(new BigDecimal("300.000000"), snapshot.getAvailableAmount());
        assertEquals(new BigDecimal("50.000000"), snapshot.getFrozenAmount());
        assertEquals(new BigDecimal("400.000000"), snapshot.getMarketValue());
        assertEquals(BigDecimal.ZERO, snapshot.getDailyIncome());
    }

    @Test
    void assetSnapshotUpdatesExistingSnapshot() {
        WealthAccount account = new WealthAccount();
        account.setId(20L);
        account.setTotalAsset(new BigDecimal("1000.000000"));
        account.setAvailableCash(new BigDecimal("200.000000"));
        WealthAccountAsset existing = new WealthAccountAsset();
        existing.setId(88L);
        when(wealthAccountMapper.selectById(20L)).thenReturn(account);
        when(accountPositionMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountAssetMapper.updateById(existing)).thenReturn(1);
        when(wealthAccountAssetMapper.selectOne(any())).thenReturn(existing);

        accountLedgerService.createAssetSnapshot(20L);

        verify(wealthAccountAssetMapper).updateById(existing);
        verify(wealthAccountAssetMapper, never()).insert(any(WealthAccountAsset.class));
        assertEquals(BigDecimal.ZERO, existing.getMarketValue());
    }

    @Test
    void assetSnapshotRejectsMissingAccount() {
        when(wealthAccountMapper.selectById(20L)).thenReturn(null);

        assertEquals(404, assertThrows(com.example.advisor.common.exception.BusinessException.class,
                () -> accountLedgerService.createAssetSnapshot(20L)).getCode());
    }

    @Test
    void incomeDetailDefaultsTypeAndAmounts() {
        accountLedgerService.createIncomeDetail(20L, 40L, 50L, null, " ");

        ArgumentCaptor<IncomeDetail> captor = ArgumentCaptor.forClass(IncomeDetail.class);
        verify(incomeDetailMapper).insert(captor.capture());
        IncomeDetail detail = captor.getValue();
        assertEquals(20L, detail.getAccountId());
        assertEquals(40L, detail.getProductId());
        assertEquals(50L, detail.getFundId());
        assertEquals("SETTLEMENT", detail.getIncomeType());
        assertEquals(BigDecimal.ZERO, detail.getIncomeAmount());
        assertEquals(BigDecimal.ZERO, detail.getAccumulatedIncome());
        assertNotNull(detail.getIncomeDate());
    }

    @Test
    void legacyFeeDefaultsCustomerTypeAndCalculationBase() {
        WealthAccount account = new WealthAccount();
        account.setCustomerId(30L);
        when(wealthAccountMapper.selectById(20L)).thenReturn(account);
        when(businessNoAllocator.nextLedgerNo("FEE")).thenReturn("FEE202612190001");

        accountLedgerService.createFeeDetail(20L, 40L,
                new BigDecimal("2.000000"), new BigDecimal("0.020000"),
                " ", "管理费");

        ArgumentCaptor<FeeDetail> captor = ArgumentCaptor.forClass(FeeDetail.class);
        verify(feeDetailMapper).insert(captor.capture());
        FeeDetail fee = captor.getValue();
        assertEquals(30L, fee.getCustomerId());
        assertEquals("SERVICE_FEE", fee.getFeeType());
        assertEquals(new BigDecimal("2.000000"), fee.getFeeAmount());
        assertEquals(new BigDecimal("100.000000"), fee.getCalculationBase());
        assertEquals("CHARGED", fee.getStatus());
    }

    @Test
    void tracedTransactionFlowWritesStructuredSourceFields() {
        LedgerTraceContext trace = traceContext("BUY");
        when(transactionFlowMapper.selectOne(any())).thenReturn(null);
        when(businessNoAllocator.nextLedgerNo("TF")).thenReturn("TF202612190001");
        when(transactionFlowMapper.insert(any(TransactionFlow.class))).thenReturn(1);

        accountLedgerService.createTransactionFlow(trace, 20L, 30L, 40L, "BUY_CONFIRM",
                new BigDecimal("100.000000"), new BigDecimal("900.000000"),
                new BigDecimal("800.000000"), "确认买入");

        ArgumentCaptor<TransactionFlow> captor = ArgumentCaptor.forClass(TransactionFlow.class);
        verify(transactionFlowMapper).insert(captor.capture());
        TransactionFlow flow = captor.getValue();
        assertEquals(10L, flow.getTradeOrderId());
        assertEquals(11L, flow.getDeliveryOrderId());
        assertEquals("CLIENT:TO202606150001", flow.getBusinessKey());
        assertEquals("CLIENT_BUY", flow.getSourceType());
        assertEquals(10L, flow.getSourceId());
        assertTrue(flow.getIdempotencyKey().contains("DELIVERY:11"));
    }

    @Test
    void tracedTransactionFlowIsIdempotent() {
        TransactionFlow existing = new TransactionFlow();
        existing.setId(99L);
        when(transactionFlowMapper.selectOne(any())).thenReturn(existing);

        TransactionFlow result = accountLedgerService.createTransactionFlow(traceContext("BUY"), 20L, 30L, 40L,
                "BUY_CONFIRM", BigDecimal.TEN, null, BigDecimal.ONE, "重复回调");

        assertSame(existing, result);
        verify(transactionFlowMapper, never()).insert(any(TransactionFlow.class));
    }

    @Test
    void tracedTransactionFlowRejectsMissingSourceContext() {
        assertEquals(400, assertThrows(com.example.advisor.common.exception.BusinessException.class,
                () -> accountLedgerService.createTransactionFlow(null, 20L, 30L, 40L,
                        "BUY_CONFIRM", BigDecimal.TEN, null, BigDecimal.ONE, "缺少来源")).getCode());
    }

    @Test
    void tracedTransactionFlowInsertFailureIsReported() {
        when(transactionFlowMapper.selectOne(any())).thenReturn(null);
        when(businessNoAllocator.nextLedgerNo("TF")).thenReturn("TF202612190001");
        when(transactionFlowMapper.insert(any(TransactionFlow.class))).thenReturn(0);

        assertEquals(500, assertThrows(com.example.advisor.common.exception.BusinessException.class,
                () -> accountLedgerService.createTransactionFlow(traceContext("BUY"), 20L, 30L, 40L,
                        "BUY_CONFIRM", BigDecimal.TEN, null, BigDecimal.ONE, "写入失败")).getCode());
    }

    @Test
    void legacyTransactionFlowWritesDefaultIdempotencyKey() {
        when(businessNoAllocator.nextLedgerNo("TF")).thenReturn("TF202612190001");

        accountLedgerService.createTransactionFlow(20L, 30L, 40L, "OPEN_ACCOUNT",
                new BigDecimal("50000.000000"), BigDecimal.ZERO,
                new BigDecimal("50000.000000"), "寮€鎴峰叆閲?");

        ArgumentCaptor<TransactionFlow> captor = ArgumentCaptor.forClass(TransactionFlow.class);
        verify(transactionFlowMapper).insert(captor.capture());
        TransactionFlow flow = captor.getValue();
        assertEquals("OPEN_ACCOUNT", flow.getSourceType());
        assertEquals(20L, flow.getSourceId());
        assertTrue(flow.getBusinessKey().startsWith("OPEN_ACCOUNT:ACCOUNT:20:FLOW:TF"));
        assertTrue(flow.getIdempotencyKey().startsWith("FLOW:TF"));
    }

    @Test
    void debitedFeeLinksFlowTradeAndDelivery() {
        WealthAccount account = new WealthAccount();
        account.setCustomerId(30L);
        when(wealthAccountMapper.selectById(20L)).thenReturn(account);
        when(feeDetailMapper.selectOne(any())).thenReturn(null);
        when(businessNoAllocator.nextLedgerNo("FEE")).thenReturn("FEE202612190001");
        when(feeDetailMapper.insert(any(FeeDetail.class))).thenReturn(1);

        accountLedgerService.createFeeDetail(traceContext("BUY"), 20L, 40L, 88L,
                new BigDecimal("1.000000"), new BigDecimal("0.010000"),
                "TRANSACTION_FEE", "交易费用");

        ArgumentCaptor<FeeDetail> captor = ArgumentCaptor.forClass(FeeDetail.class);
        verify(feeDetailMapper).insert(captor.capture());
        FeeDetail fee = captor.getValue();
        assertEquals(88L, fee.getTransactionFlowId());
        assertEquals(10L, fee.getTradeOrderId());
        assertEquals(11L, fee.getDeliveryOrderId());
        assertEquals("CLIENT:TO202606150001", fee.getBusinessKey());
        assertEquals("DEBITED", fee.getStatus());
    }

    @Test
    void debitedFeeIsIdempotent() {
        FeeDetail existing = new FeeDetail();
        existing.setId(77L);
        when(feeDetailMapper.selectOne(any())).thenReturn(existing);

        FeeDetail result = accountLedgerService.createFeeDetail(traceContext("BUY"), 20L, 40L, 88L,
                BigDecimal.ONE, new BigDecimal("0.010000"), "TRANSACTION_FEE", "重复费用");

        assertSame(existing, result);
        verify(feeDetailMapper, never()).insert(any(FeeDetail.class));
    }

    @Test
    void debitedFeeRequiresDeliveryContext() {
        TradeOrder order = new TradeOrder();
        order.setId(10L);
        order.setOrderNo("TO202606150001");
        order.setBusinessKey("CLIENT:TO202606150001");
        order.setOrderType("BUY");
        order.setWealthAccountId(20L);
        LedgerTraceContext withoutDelivery = LedgerTraceContext.forOrder(order, "BUY_CONFIRM");

        assertEquals(400, assertThrows(com.example.advisor.common.exception.BusinessException.class,
                () -> accountLedgerService.createFeeDetail(withoutDelivery, 20L, 40L, 88L,
                        BigDecimal.ONE, BigDecimal.ONE, "TRANSACTION_FEE", "缺少交割")).getCode());
    }

    @Test
    void debitedFeeInsertFailureIsReported() {
        when(feeDetailMapper.selectOne(any())).thenReturn(null);
        when(businessNoAllocator.nextLedgerNo("FEE")).thenReturn("FEE202612190001");
        when(feeDetailMapper.insert(any(FeeDetail.class))).thenReturn(0);

        assertEquals(500, assertThrows(com.example.advisor.common.exception.BusinessException.class,
                () -> accountLedgerService.createFeeDetail(traceContext("BUY"), 20L, 40L, 88L,
                        BigDecimal.ONE, BigDecimal.ONE, "TRANSACTION_FEE", "写入失败")).getCode());
    }

    @Test
    void nonPositiveFeeIsNotCreated() {
        FeeDetail result = accountLedgerService.createFeeDetail(traceContext("BUY"), 20L, 40L, 88L,
                BigDecimal.ZERO, new BigDecimal("0.010000"), "TRANSACTION_FEE", "零费用");

        assertNull(result);
        verify(feeDetailMapper, never()).insert(any(FeeDetail.class));
    }

    private LedgerTraceContext traceContext(String orderType) {
        TradeOrder order = new TradeOrder();
        order.setId(10L);
        order.setOrderNo("TO202606150001");
        order.setBusinessKey("CLIENT:TO202606150001");
        order.setOrderType(orderType);
        order.setWealthAccountId(20L);
        DeliveryOrder delivery = new DeliveryOrder();
        delivery.setId(11L);
        delivery.setWealthAccountId(20L);
        delivery.setFundId(50L);
        return LedgerTraceContext.forDelivery(order, delivery, orderType + "_CONFIRM");
    }
}
