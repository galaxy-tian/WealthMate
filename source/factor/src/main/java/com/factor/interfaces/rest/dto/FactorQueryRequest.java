package com.factor.interfaces.rest.dto;

import java.time.LocalDate;

public record FactorQueryRequest(
        String fundCode,
        String factorId,
        LocalDate startDate,
        LocalDate endDate,
        Long page,
        Long size
) {
    public FactorQueryRequest { if(page==null) page=1L; if(size==null) size=90L; }
}
