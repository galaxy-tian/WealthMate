package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RebalanceTaskCreateRequest {

    @NotBlank(message = "任务名称不能为空")
    @Size(max = 128, message = "taskName length must be less than or equal to 128")
    private String taskName;

    @NotNull(message = "productId cannot be null")
    @Min(value = 1, message = "productId must be greater than 0")
    private Long productId;

    @Size(max = 500, message = "triggerReason length must be less than or equal to 500")
    @NotBlank(message = "调仓原因不能为空")
    private String triggerReason;

    public record Target(Long fundId, java.math.BigDecimal weight) {}
    private java.util.List<Target> targets;

    @Size(max = 32, message = "sourceType length must be less than or equal to 32")
    private String sourceType;

    @Size(max = 64, message = "operatorName length must be less than or equal to 64")
    private String operatorName;
}
