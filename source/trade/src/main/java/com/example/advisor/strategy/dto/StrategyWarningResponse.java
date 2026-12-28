package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyWarningResponse {

    private Long warningId;
    private String warningNo;
    private Long strategyId;
    private String strategyName;
    private Long monitorRuleId;
    private String warningType;
    private String warningLevel;
    private String warningTitle;
    private String warningContent;
    private String warningMessage;
    private BigDecimal metricValue;
    private BigDecimal thresholdValue;
    private String warningStatus;
    private String status;
    private LocalDateTime triggerTime;
    private LocalDateTime warningTime;
    private LocalDateTime handledAt;
    private Long handledBy;
    private String handlerName;
    private String handleOpinion;
    private List<HandleLog> handleLogs = new ArrayList<>();

    @Data
    public static class HandleLog {
        private Long logId;
        private Long warningId;
        private String beforeStatus;
        private String afterStatus;
        private String operation;
        private String opinion;
        private String operatorName;
        private LocalDateTime createTime;
    }
}
