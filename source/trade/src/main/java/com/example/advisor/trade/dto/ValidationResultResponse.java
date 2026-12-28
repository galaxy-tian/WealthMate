package com.example.advisor.trade.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ValidationResultResponse {

    private String status;
    private List<String> reasons = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
}
