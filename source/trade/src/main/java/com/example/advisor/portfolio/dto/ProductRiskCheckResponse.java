package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ProductRiskCheckResponse {

    private Long productId;
    private boolean passed;
    private List<String> messages = new ArrayList<>();
}
