package com.example.advisor.factor.dto;

import lombok.Data;

@Data
public class FactorTreeResponse {

    private Long treeId;
    private String treeCode;
    private String treeName;
    private String sceneCode;
    private String description;
    private String status;
}
