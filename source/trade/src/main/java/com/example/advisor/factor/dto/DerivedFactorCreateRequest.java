package com.example.advisor.factor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class DerivedFactorCreateRequest {

    @NotBlank(message = "factorCode cannot be blank")
    @Size(max = 64, message = "factorCode length must be less than or equal to 64")
    private String factorCode;

    @NotBlank(message = "factorName cannot be blank")
    @Size(max = 128, message = "factorName length must be less than or equal to 128")
    private String factorName;

    @NotBlank(message = "targetType cannot be blank")
    @Size(max = 64, message = "targetType length must be less than or equal to 64")
    private String targetType;

    @Size(max = 1000, message = "formula length must be less than or equal to 1000")
    private String formula;

    private String factorDesc;
    private String factorCategory;
    private String normalizationMethod;
    private String missingValueMethod;
    private String outlierMethod;
    private String calculationFrequency;
    private String status;
    private Long creatorId;
    private String creatorName;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;

    private List<@NotNull(message = "componentFactorIds cannot contain null") Long> componentFactorIds;

    private List<@jakarta.validation.Valid DerivedFactorItemSaveRequest> items;
}
