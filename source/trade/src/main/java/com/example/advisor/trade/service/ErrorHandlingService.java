package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.ErrorHandlingTaskQueryRequest;
import com.example.advisor.trade.dto.ErrorHandlingTaskResponse;
import com.example.advisor.trade.dto.ErrorReplaceFundRequest;
import com.example.advisor.trade.dto.ErrorTradeActionRequest;
import com.example.advisor.trade.dto.ErrorTradeCandidateResponse;
import com.example.advisor.trade.dto.ErrorTradeQueryRequest;
import com.example.advisor.trade.dto.ErrorTradeResponse;
import com.example.advisor.trade.dto.ValidationResultResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.TradeOrder;

import java.util.List;

public interface ErrorHandlingService {

    PageResult<ErrorHandlingTaskResponse> searchErrorTasks(ErrorHandlingTaskQueryRequest request);

    PageResult<ErrorTradeResponse> searchErrorTrades(ErrorTradeQueryRequest request);

    ErrorTradeResponse getErrorTradeDetail(Long errorId);

    List<ErrorTradeCandidateResponse> listCandidates(Long errorId);

    List<ErrorTradeCandidateResponse> refreshCandidates(Long errorId);

    void selectReplacement(Long errorId, ErrorTradeActionRequest request);

    ValidationResultResponse validatePlan(Long errorId, ErrorTradeActionRequest request);

    Long createRetryOrder(Long errorId, ErrorTradeActionRequest request);

    Long resubmitErrorTrade(Long errorId);

    void analyze(Long errorId, ErrorTradeActionRequest request);

    void resolve(Long errorId, ErrorTradeActionRequest request);

    void ignore(Long errorId, ErrorTradeActionRequest request);

    void close(Long errorId, ErrorTradeActionRequest request);

    void createRecordForFailedSettlement(TradeOrder order, DeliveryOrder delivery);

    void replaceFund(ErrorReplaceFundRequest request);

    Long resubmit(Long errorTaskId);
}
