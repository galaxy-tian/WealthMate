package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientAssetSummaryResponse;
import com.example.advisor.client.dto.ClientFlowQueryRequest;
import com.example.advisor.client.dto.ClientHomeSummaryResponse;
import com.example.advisor.client.dto.ClientIncomeItemResponse;
import com.example.advisor.client.dto.ClientIncomeQueryRequest;
import com.example.advisor.client.dto.ClientProfileSummaryResponse;
import com.example.advisor.client.dto.ClientTransactionFlowItemResponse;
import com.example.advisor.common.api.PageResult;

public interface ClientAssetService {

    ClientHomeSummaryResponse homeSummary(String authorization);

    ClientAssetSummaryResponse currentAccount(String authorization);

    ClientAssetSummaryResponse assetSummary(String authorization);

    ClientProfileSummaryResponse profileSummary(String authorization);

    PageResult<ClientIncomeItemResponse> incomeDetails(String authorization, ClientIncomeQueryRequest request);

    PageResult<ClientTransactionFlowItemResponse> transactionFlows(String authorization, ClientFlowQueryRequest request);
}
