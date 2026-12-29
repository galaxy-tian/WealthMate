package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
public class TradeChartsResponse {

    private List<NameValueItem> tradeStatusDistribution = new ArrayList<>();
    private List<NameValueItem> orderTypeDistribution = new ArrayList<>();
    private List<NameValueItem> settlementResultDistribution = new ArrayList<>();
    private List<DateValueItem> recentTradeAmountTrend = new ArrayList<>();
    private List<DateValueItem> recentTradeCountTrend = new ArrayList<>();
    private List<NameValueItem> errorTaskStatusDistribution = new ArrayList<>();
    private List<NameValueItem> rebalanceTaskStatusDistribution = new ArrayList<>();

    @Data
    public static class NameValueItem {
        private String name;
        private BigDecimal value;
    }

    @Data
    public static class DateValueItem {
        private LocalDate date;
        private BigDecimal value;
    }
}
