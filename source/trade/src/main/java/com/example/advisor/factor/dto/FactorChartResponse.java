package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class FactorChartResponse {

    private Long factorId;
    private String factorName;
    private String targetType;
    private Long targetId;
    private List<Point> series;

    @Data
    public static class Point {
        private LocalDate date;
        private BigDecimal value;
    }
}
