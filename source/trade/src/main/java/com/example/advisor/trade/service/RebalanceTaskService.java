package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.RebalanceTaskActionRequest;
import com.example.advisor.trade.dto.RebalanceTaskCreateRequest;
import com.example.advisor.trade.dto.RebalanceTaskDiffResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailItemResponse;
import com.example.advisor.trade.dto.RebalanceTaskQueryRequest;
import com.example.advisor.trade.dto.RebalanceTaskResponse;
import com.example.advisor.trade.dto.TradeOrderResponse;

import java.util.List;
import java.util.Map;

public interface RebalanceTaskService {

    Long createTask(RebalanceTaskCreateRequest request);

    void updateTask(Long taskId, RebalanceTaskCreateRequest request);

    PageResult<RebalanceTaskResponse> searchTasks(RebalanceTaskQueryRequest request);

    RebalanceTaskDetailResponse getTaskDetail(Long taskId);

    Map<String, Object> validateTask(Long taskId);

    void submitTask(Long taskId, RebalanceTaskActionRequest request);

    void approveTask(Long taskId, RebalanceTaskActionRequest request);

    void confirmTask(Long taskId, RebalanceTaskActionRequest request);

    void rejectTask(Long taskId, RebalanceTaskActionRequest request);

    void cancelTask(Long taskId, RebalanceTaskActionRequest request);

    List<RebalanceTaskDetailItemResponse> listTaskDetails(Long taskId);

    RebalanceTaskDiffResponse getTaskDiff(Long taskId);

    List<TradeOrderResponse> generateOrders(Long taskId);

    List<TradeOrderResponse> listTradeOrders(Long taskId);
}
