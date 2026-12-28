package com.example.advisor.strategy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.strategy.dto.BacktestQueryRequest;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
import com.example.advisor.strategy.entity.StrategyBacktest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface StrategyBacktestMapper extends BaseMapper<StrategyBacktest> {

    @org.apache.ibatis.annotations.Select("SELECT COUNT(*) FROM ua_handoff WHERE backtest_id=#{id}")
    int handoffCount(@Param("id") Long id);

    List<StrategyBacktestResponse> selectBacktestList(@Param("strategyId") Long strategyId);

    Page<StrategyBacktestResponse> selectBacktestPage(Page<StrategyBacktestResponse> page,
                                                      @Param("query") BacktestQueryRequest query);

    StrategyBacktestResponse selectBacktestDetail(@Param("backtestId") Long backtestId);
}
