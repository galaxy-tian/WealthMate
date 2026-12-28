package com.example.advisor.fund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundProfileResponse;
import com.example.advisor.fund.dto.FundQueryRequest;
import com.example.advisor.fund.entity.Fund;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FundMapper extends BaseMapper<Fund> {

    Page<FundListResponse> selectFundPage(Page<FundListResponse> page, @Param("query") FundQueryRequest query);

    FundProfileResponse selectFundProfile(@Param("fundId") Long fundId);
}
