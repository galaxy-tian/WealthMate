package com.example.advisor.strategy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.strategy.entity.StrategyBacktestAssetSnapshot;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StrategyBacktestAssetSnapshotMapper extends BaseMapper<StrategyBacktestAssetSnapshot> {
}
