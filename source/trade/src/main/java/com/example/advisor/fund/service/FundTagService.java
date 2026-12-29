package com.example.advisor.fund.service;

import com.example.advisor.fund.dto.FundTagResponse;

import java.util.List;

public interface FundTagService {

    List<FundTagResponse> listTags(String tagType);
}
