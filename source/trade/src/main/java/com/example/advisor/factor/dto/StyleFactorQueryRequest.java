package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class StyleFactorQueryRequest {

    private String styleName;
    private String keyword;
    private Long factorId;
    private String status;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
