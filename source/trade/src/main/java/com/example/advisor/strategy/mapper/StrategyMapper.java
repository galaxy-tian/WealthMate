package com.example.advisor.strategy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.strategy.dto.StrategyQueryRequest;
import com.example.advisor.strategy.dto.StrategyResponse;
import com.example.advisor.strategy.entity.Strategy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StrategyMapper extends BaseMapper<Strategy> {

    @org.apache.ibatis.annotations.Select("SELECT digest FROM ua_handoff WHERE strategy_id=#{id} FOR UPDATE")
    String lockResearchSignal(@Param("id") Long id);

    default void checkAllocationEditable(Long id) {
        if (lockResearchSignal(id) != null)
            throw new com.example.advisor.common.exception.BusinessException(409,
                    "研究交接策略已绑定配权方案，请提交新方案并重新回测");
    }

    Page<StrategyResponse> selectStrategyPage(Page<StrategyResponse> page, @Param("query") StrategyQueryRequest query);

    StrategyResponse selectStrategyDetail(@Param("strategyId") Long strategyId);
}
