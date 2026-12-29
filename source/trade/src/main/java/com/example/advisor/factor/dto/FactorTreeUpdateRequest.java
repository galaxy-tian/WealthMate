package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FactorTreeUpdateRequest {

    @Size(max = 128, message = "treeName length must be less than or equal to 128")
    private String treeName;

    @Size(max = 64, message = "sceneCode length must be less than or equal to 64")
    private String sceneCode;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;

    @Size(max = 32, message = "status length must be less than or equal to 32")
    private String status;
}
