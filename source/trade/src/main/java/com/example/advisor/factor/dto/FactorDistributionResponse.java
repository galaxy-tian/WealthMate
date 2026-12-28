package com.example.advisor.factor.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class FactorDistributionResponse {

    private Long factorId;
    private String factorName;
    private LocalDate valueDate;
    private List<Bucket> buckets;

    @Data
    public static class Bucket {
        private String name;
        private Long count;
    }
}
