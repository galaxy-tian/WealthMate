package com.example.advisor.strategy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.entity.StrategyHolding;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface StrategyHoldingMapper extends BaseMapper<StrategyHolding> {

    int batchInsert(@Param("records") List<StrategyHolding> records);

    List<StrategyHoldingResponse> selectHoldingList(@Param("strategyId") Long strategyId);
}
