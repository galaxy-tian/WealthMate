package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.IncomeDetail;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.support.LedgerTraceContext;

public interface AccountLedgerService {

    FeeDetail recordClientFee(LedgerTraceContext trace, Long accountId, Long productId, Long transactionFlowId,
                              java.math.BigDecimal base, java.math.BigDecimal amount, java.math.BigDecimal rate,
                              String feeType, String remark);

    void releaseUnfilledPurchase(com.example.advisor.trade.entity.TradeOrder order,
                                 com.example.advisor.trade.entity.WealthAccount account,
                                 java.math.BigDecimal filled);

    void releaseCancelledPurchase(com.example.advisor.trade.entity.TradeOrder order);


    void createAssetSnapshot(Long accountId);

    void createIncomeDetail(Long accountId, Long productId, Long fundId, java.math.BigDecimal incomeAmount, String incomeType);

    void createFeeDetail(Long accountId, Long productId, java.math.BigDecimal feeAmount, java.math.BigDecimal feeRate, String feeType, String remark);

    void createFeeDetail(Long accountId, Long productId, Long orderId, Long tradeOrderId, Long settlementId,
                         java.math.BigDecimal feeAmount, java.math.BigDecimal feeRate, String feeType, String remark);

    FeeDetail createFeeDetail(LedgerTraceContext traceContext, Long accountId, Long productId, Long transactionFlowId,
                              java.math.BigDecimal feeAmount, java.math.BigDecimal feeRate, String feeType, String remark);

    void createTransactionFlow(Long accountId, Long customerId, Long productId, String flowType, java.math.BigDecimal amount,
                               java.math.BigDecimal beforeAmount, java.math.BigDecimal afterAmount, String remark);

    TransactionFlow createTransactionFlow(LedgerTraceContext traceContext, Long accountId, Long customerId, Long productId,
                                          String flowType, java.math.BigDecimal amount,
                                          java.math.BigDecimal beforeAmount, java.math.BigDecimal afterAmount,
                                          String remark);

    PageResult<WealthAccountAsset> searchAssets(Long accountId, Integer pageNo, Integer pageSize);

    PageResult<WealthAccountAsset> searchAssets(Long accountId, Integer pageNo, Integer pageSize, boolean includeTestData);

    PageResult<IncomeDetail> searchIncomeDetails(Long accountId, Long productId, Long fundId, Integer pageNo, Integer pageSize);

    PageResult<IncomeDetail> searchIncomeDetails(Long accountId, Long productId, Long fundId, Integer pageNo, Integer pageSize, boolean includeTestData);

    PageResult<FeeDetail> searchFeeDetails(Long accountId, Long productId, Integer pageNo, Integer pageSize);

    PageResult<FeeDetail> searchFeeDetails(Long accountId, Long productId, Integer pageNo, Integer pageSize, boolean includeTestData);

    PageResult<TransactionFlow> searchTransactionFlows(Long accountId, Long customerId, Long productId, String flowType,
                                                       Integer pageNo, Integer pageSize);

    PageResult<TransactionFlow> searchTransactionFlows(Long accountId, Long customerId, Long productId, String flowType,
                                                       Integer pageNo, Integer pageSize, boolean includeTestData);
}
