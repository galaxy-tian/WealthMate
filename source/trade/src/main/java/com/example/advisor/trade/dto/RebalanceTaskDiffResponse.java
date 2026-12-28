package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class RebalanceTaskDiffResponse {

    private Long taskId;
    private Long productId;
    private List<WeightItem> beforeHoldings = new ArrayList<>();
    private List<WeightItem> afterHoldings = new ArrayList<>();
    private List<RebalanceTaskDetailItemResponse> details = new ArrayList<>();

    @Data
    public static class WeightItem {
        private Long fundId;
        private String fundCode;
        private String fundName;
        private BigDecimal weight;
    }
}
