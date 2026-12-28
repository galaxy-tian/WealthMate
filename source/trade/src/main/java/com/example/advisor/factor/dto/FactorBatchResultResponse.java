package com.example.advisor.factor.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class FactorBatchResultResponse {

    private Long batchId;
    private String batchNo;
    private Integer totalCount;
    private Integer successCount;
    private Integer failCount;
    private List<String> errorMessages;
}
