package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class StrategyUpdateRequest {

    @NotBlank(message = "strategyCode cannot be blank")
    @Size(max = 64, message = "strategyCode length must be less than or equal to 64")
    private String strategyCode;

    @NotBlank(message = "strategyName cannot be blank")
    @Size(max = 128, message = "strategyName length must be less than or equal to 128")
    private String strategyName;

    @NotBlank(message = "strategyType cannot be blank")
    @Size(max = 64, message = "strategyType length must be less than or equal to 64")
    private String strategyType;

    @NotBlank(message = "riskLevel cannot be blank")
    @Size(max = 32, message = "riskLevel length must be less than or equal to 32")
    private String riskLevel;

    @Size(max = 255, message = "investmentObjective length must be less than or equal to 255")
    private String investmentObjective;

    @Size(max = 64, message = "investmentHorizon length must be less than or equal to 64")
    private String investmentHorizon;

    private BigDecimal targetReturn;
    private BigDecimal maxDrawdownLimit;

    @Size(max = 255, message = "applicableCustomer length must be less than or equal to 255")
    private String applicableCustomer;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;

    private String status;
    private Long modifierId;
    private String modifierName;

    @Valid
    private List<StrategyAssetAllocationRequest> assetAllocations;

    @Valid
    private List<StrategyHoldingItemRequest> holdings;
}
