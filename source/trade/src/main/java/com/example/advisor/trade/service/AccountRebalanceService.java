package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.AccountRebalanceActionRequest;
import com.example.advisor.trade.dto.AccountRebalanceCreateRequest;
import com.example.advisor.trade.dto.AccountRebalancePreviewResponse;
import com.example.advisor.trade.dto.AccountRebalanceQueryRequest;
import com.example.advisor.trade.dto.AccountRebalanceResponse;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.dto.ValidationResultResponse;

import java.util.List;

public interface AccountRebalanceService {

    PageResult<AccountRebalanceResponse> search(AccountRebalanceQueryRequest request);

    AccountRebalanceResponse getDetail(Long id);

    Long create(AccountRebalanceCreateRequest request);

    AccountRebalancePreviewResponse preview(Long id);

    ValidationResultResponse validate(Long id);

    void confirm(Long id, AccountRebalanceActionRequest request);

    void approve(Long id, AccountRebalanceActionRequest request);

    void reject(Long id, AccountRebalanceActionRequest request);

    void cancel(Long id, AccountRebalanceActionRequest request);

    TradeOrderResponse generateOrder(Long id);

    List<TradeOrderResponse> generateOrders(Long id);
}
