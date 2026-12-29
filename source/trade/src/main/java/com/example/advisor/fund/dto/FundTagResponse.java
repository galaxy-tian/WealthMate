package com.example.advisor.fund.dto;

import lombok.Data;

@Data
public class FundTagResponse {

    private Long tagId;
    private String tagCode;
    private String tagName;
    private String tagType;
}
