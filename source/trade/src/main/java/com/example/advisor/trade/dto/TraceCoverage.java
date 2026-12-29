package com.example.advisor.trade.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class TraceCoverage extends TraceMetrics {
    private String accountNo;
    private int pageNo;
    private int pageSize;
    private List<Row> records;

    @Data
    public static class Row {
        private String flowNo;
        private String flowType;
        private Long tradeOrderId;
        private Long deliveryOrderId;
        private String orderNo;
        private String deliveryNo;
        private String businessKey;
        private String sourceType;
        private String idempotencyKey;
        private String missing;
    }
}
