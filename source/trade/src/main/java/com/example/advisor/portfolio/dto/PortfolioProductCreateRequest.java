package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioProductCreateRequest {

    @NotBlank(message = "productCode cannot be blank")
    @Size(max = 64, message = "productCode length must be less than or equal to 64")
    private String productCode;

    @NotBlank(message = "productName cannot be blank")
    @Size(max = 128, message = "productName length must be less than or equal to 128")
    private String productName;

    @Min(value = 1, message = "strategyId must be greater than 0")
    private Long strategyId;

    @NotBlank(message = "riskLevel cannot be blank")
    @Size(max = 32, message = "riskLevel length must be less than or equal to 32")
    private String riskLevel;

    @Size(max = 32, message = "investPeriod length must be less than or equal to 32")
    private String investPeriod;

    @Size(max = 64, message = "investmentHorizon length must be less than or equal to 64")
    private String investmentHorizon;

    private Integer minHoldingDays;

    private BigDecimal targetReturn;

    @Size(max = 255, message = "suitableCustomer length must be less than or equal to 255")
    private String suitableCustomer;

    @Size(max = 255, message = "productTags length must be less than or equal to 255")
    private String productTags;

    @Size(max = 500, message = "productSummary length must be less than or equal to 500")
    private String productSummary;

    @Size(max = 64, message = "productType length must be less than or equal to 64")
    private String productType;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;

    private BigDecimal currentScale;

    private BigDecimal scaleLimit;

    @Size(max = 64, message = "creatorName length must be less than or equal to 64")
    private String creatorName;
    private com.fasterxml.jackson.databind.node.ObjectNode formMetadata;
    @jakarta.validation.Valid private InitialProductRule initialRule;
}
