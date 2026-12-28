package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class FundProfileResponse {

    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private String companyName;
    private LocalDateTime inceptionDate;
    private List<String> managers;
    private List<FundTagDTO> tags;
    private List<FundNavDTO> navList;
}
