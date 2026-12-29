package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProductDisclosureRequest {

    @NotBlank(message = "title cannot be blank")
    @Size(max = 255, message = "title length must be less than or equal to 255")
    private String title;

    @NotBlank(message = "disclosureType cannot be blank")
    @Size(max = 64, message = "disclosureType length must be less than or equal to 64")
    private String disclosureType;

    private String content;

    @Size(max = 500, message = "fileUrl length must be less than or equal to 500")
    private String fileUrl;

    private LocalDateTime publishTime;
    private String status;
    private String visibilityScope;
    private java.util.List<Long> targetCustomerIds;
}
