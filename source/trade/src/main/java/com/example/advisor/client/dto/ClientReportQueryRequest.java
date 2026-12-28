package com.example.advisor.client.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class ClientReportQueryRequest {

    private String reportType;
    private Long productId;
    private Integer year;

    @Min(value = 1, message = "page must be greater than 0")
    private Integer page = 1;

    @Min(value = 1, message = "size must be greater than 0")
    private Integer size = 10;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize;

    public long resolvedPage() {
        return pageNo != null ? pageNo : page;
    }

    public long resolvedSize() {
        return pageSize != null ? pageSize : size;
    }
}
