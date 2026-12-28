package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.entity.AccountPosition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AccountPositionMapper extends BaseMapper<AccountPosition> {

    List<AccountPositionResponse> selectPositionList(@Param("wealthAccountId") Long wealthAccountId);
}
