package com.factor.domain.factor;

import java.math.BigDecimal;
import java.util.List;

public record StyleFactorCreateRequest(
        String name,
        List<Item> items,
        String description
) {
    public StyleFactorCreateRequest(String name, List<Item> items) { this(name,items,null); }
    public record Item(String derivativeFactorId, BigDecimal weight) {}
}
