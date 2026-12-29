package com.example.advisor.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortfolioDiagnosisWarning {

    private String code;
    private String level;
    private String message;
}
