package com.example.advisor.factor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FactorCreateRequest {

    @NotBlank(message = "factorCode cannot be blank")
    @Size(max = 64, message = "factorCode length must be less than or equal to 64")
    private String factorCode;

    @NotBlank(message = "factorName cannot be blank")
    @Size(max = 128, message = "factorName length must be less than or equal to 128")
    private String factorName;

    @NotBlank(message = "factorType cannot be blank")
    @Size(max = 64, message = "factorType length must be less than or equal to 64")
    private String factorType;

    @Size(max = 64, message = "factorCategory length must be less than or equal to 64")
    private String factorCategory;

    @NotBlank(message = "targetType cannot be blank")
    @Size(max = 64, message = "targetType length must be less than or equal to 64")
    private String targetType;

    @NotBlank(message = "sourceType cannot be blank")
    @Size(max = 64, message = "sourceType length must be less than or equal to 64")
    private String sourceType;

    @Size(max = 128, message = "dataSource length must be less than or equal to 128")
    private String dataSource;

    @Size(max = 32, message = "valueUnit length must be less than or equal to 32")
    private String valueUnit;

    @Size(max = 32, message = "calculationFrequency length must be less than or equal to 32")
    private String calculationFrequency;

    @Size(max = 1000, message = "formula length must be less than or equal to 1000")
    private String formula;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;

    @Size(max = 500, message = "applicableScope length must be less than or equal to 500")
    private String applicableScope;
}
