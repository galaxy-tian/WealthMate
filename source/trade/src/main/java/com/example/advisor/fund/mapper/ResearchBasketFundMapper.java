package com.example.advisor.fund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.entity.ResearchBasketFund;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ResearchBasketFundMapper extends BaseMapper<ResearchBasketFund> {

    int batchInsert(@Param("records") List<ResearchBasketFund> records);

    List<FundListResponse> selectFundsByBasketId(@Param("basketId") Long basketId);
}
