package com.factor.domain.factor;

import java.math.BigDecimal;
import java.util.List;

public record DerivativeFactorCreateRequest(
        String name,
        List<Item> items,
        String formula,
        String code,
        String description
) {
    public DerivativeFactorCreateRequest(String name, List<Item> items, String formula) { this(name,items,formula,null,null); }
    public record Item(String baseFactorId, BigDecimal weight) {}
}
