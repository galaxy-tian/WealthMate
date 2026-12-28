package com.example.advisor.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrendItemResponse {

    private LocalDate date;
    private BigDecimal value;
    private BigDecimal amount;
}
