package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("error_trade_replacement_candidate")
public class ErrorTradeReplacementCandidate {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long errorRecordId;
    private Long candidateFundId;
    private BigDecimal similarityScore;
    private Boolean riskMatch;
    private Boolean typeMatch;
    private BigDecimal liquidityScore;
    private String selectionReason;
    private Boolean recommended;
    private LocalDateTime createTime;
}
