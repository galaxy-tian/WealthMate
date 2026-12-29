package com.example.advisor.client.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
public class ClientIncomeQueryRequest extends ClientPageQuery {

    private String incomeType;
    private Long productId;
    private Long fundId;
    private LocalDate startDate;
    private LocalDate endDate;
}
