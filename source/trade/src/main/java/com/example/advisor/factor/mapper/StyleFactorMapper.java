package com.example.advisor.factor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.factor.entity.StyleFactor;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StyleFactorMapper extends BaseMapper<StyleFactor> {
    @org.apache.ibatis.annotations.Select("SELECT COUNT(DISTINCT target_id) FROM factor_value WHERE factor_id=#{id} AND target_type='FUND'")
    int countFunds(@org.apache.ibatis.annotations.Param("id") Long id);
}
