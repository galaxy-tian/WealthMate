package com.example.advisor.trade.service;

import com.example.advisor.trade.dto.TradeChartsResponse;

public interface TradeChartsService {

    TradeChartsResponse getCharts(Integer days);
}
