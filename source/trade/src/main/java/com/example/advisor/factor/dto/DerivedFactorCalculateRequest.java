package com.example.advisor.factor.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class DerivedFactorCalculateRequest {

    private LocalDate valueDate;

    private LocalDate calculationDate;

    private String targetType;

    private List<Long> targetIds;

    private List<Long> fundIds;

    private Boolean overwrite;

    private String operatorName;
}
