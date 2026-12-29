package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FactorTreeNodeUpdateRequest {

    @Min(value = 1, message = "parentId must be greater than 0")
    private Long parentId;

    @Size(max = 128, message = "nodeName length must be less than or equal to 128")
    private String nodeName;

    private Integer sortNo;
}
