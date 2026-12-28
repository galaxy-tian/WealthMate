package com.example.advisor.client.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
public class ClientOrderQueryRequest extends ClientPageQuery {

    private String keyword;
    private String orderType;
    private String orderStatus;
    private String status;
    private Long productId;
    private LocalDate startDate;
    private LocalDate endDate;
}
