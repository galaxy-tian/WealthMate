package com.example.advisor.factor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FactorTreeCreateRequest {

    @NotBlank(message = "treeCode cannot be blank")
    @Size(max = 64, message = "treeCode length must be less than or equal to 64")
    private String treeCode;

    @NotBlank(message = "treeName cannot be blank")
    @Size(max = 128, message = "treeName length must be less than or equal to 128")
    private String treeName;

    @Size(max = 64, message = "sceneCode length must be less than or equal to 64")
    private String sceneCode;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;
}
