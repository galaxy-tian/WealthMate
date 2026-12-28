package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class PortfolioProductChartsResponse {

    private PortfolioProductResponse productInfo;
    private List<DateValueItem> navLine = new ArrayList<>();
    private List<DateValueItem> returnLine = new ArrayList<>();
    private List<NameValueItem> holdingWeightPie = new ArrayList<>();
    private List<NameValueItem> fundContributionBar = new ArrayList<>();
    private List<TimelineItem> disclosureTimeline = new ArrayList<>();
    private PortfolioProductRuleResponse tradeRuleSummary;

    @Data
    public static class DateValueItem {
        private LocalDate date;
        private BigDecimal value;
    }

    @Data
    public static class NameValueItem {
        private String name;
        private BigDecimal value;
    }

    @Data
    public static class TimelineItem {
        private Long id;
        private String title;
        private String type;
        private String status;
        private LocalDateTime time;
    }
}
