package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientFeeSummaryResponse {

    private BigDecimal currentMonthFee = BigDecimal.ZERO;
    private BigDecimal currentYearFee = BigDecimal.ZERO;
    private BigDecimal totalFee = BigDecimal.ZERO;
    private BigDecimal pendingAdviceFee;
    private BigDecimal pendingFee = BigDecimal.ZERO;
    private List<AmountGroup> typeAmounts = new ArrayList<>();
    private List<AmountGroup> productAmounts = new ArrayList<>();
    private List<TrendPoint> trends = new ArrayList<>();

    @Data
    public static class AmountGroup {
        private String code;
        private String name;
        private BigDecimal amount = BigDecimal.ZERO;
    }

    @Data
    public static class TrendPoint {
        private String month;
        private BigDecimal amount = BigDecimal.ZERO;
    }
}
