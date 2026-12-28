package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.AccountDeviationResponse;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.dto.WealthAccountOpenRequest;
import com.example.advisor.trade.dto.WealthAccountQueryRequest;
import com.example.advisor.trade.dto.PurchasePosting;
import com.example.advisor.trade.dto.WealthAccountResponse;

import java.util.List;

public interface WealthAccountService {

    Long openAccount(WealthAccountOpenRequest request);

    PageResult<WealthAccountResponse> searchAccounts(WealthAccountQueryRequest request);

    WealthAccountResponse getDetail(Long wealthAccountId);

    List<PurchasePosting> purchasePostings(Long wealthAccountId);

    List<WealthAccountResponse> listByCustomer(Long customerId);

    List<AccountPositionResponse> listPositions(Long wealthAccountId);

    AccountDeviationResponse analyzeDeviation(Long wealthAccountId);
}
