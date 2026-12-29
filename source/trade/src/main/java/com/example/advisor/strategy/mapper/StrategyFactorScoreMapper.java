package com.example.advisor.strategy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.strategy.dto.StrategyFactorScoreResponse;
import com.example.advisor.strategy.dto.StrategyScoreFactorValueDTO;
import com.example.advisor.strategy.entity.StrategyFactorScore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface StrategyFactorScoreMapper extends BaseMapper<StrategyFactorScore> {

    List<StrategyFactorScoreResponse> selectScoreList(@Param("strategyId") Long strategyId);

    List<StrategyScoreFactorValueDTO> selectLatestFactorValues(@Param("fundId") Long fundId, @Param("factorIds") List<Long> factorIds);

    int upsertScore(@Param("strategyId") Long strategyId,
                    @Param("fundId") Long fundId,
                    @Param("scoreDate") LocalDate scoreDate,
                    @Param("totalScore") BigDecimal totalScore,
                    @Param("detailJson") String detailJson);
}
