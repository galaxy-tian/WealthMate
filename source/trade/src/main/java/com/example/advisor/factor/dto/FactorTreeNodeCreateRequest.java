package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FactorTreeNodeCreateRequest {

    @NotNull(message = "treeId cannot be null")
    @Min(value = 1, message = "treeId must be greater than 0")
    private Long treeId;

    @Min(value = 1, message = "parentId must be greater than 0")
    private Long parentId;

    @NotBlank(message = "nodeName cannot be blank")
    @Size(max = 128, message = "nodeName length must be less than or equal to 128")
    private String nodeName;

    @NotBlank(message = "nodeType cannot be blank")
    @Size(max = 32, message = "nodeType length must be less than or equal to 32")
    private String nodeType;

    @Min(value = 1, message = "factorId must be greater than 0")
    private Long factorId;

    @NotNull(message = "sortNo cannot be null")
    private Integer sortNo = 0;
}
