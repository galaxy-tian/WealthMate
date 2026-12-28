package com.example.advisor.fund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.fund.dto.FundNavDTO;
import com.example.advisor.fund.entity.FundNav;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FundNavMapper extends BaseMapper<FundNav> {

    @Select("""
            SELECT nav_date AS navDate,
                   nav,
                   accumulated_nav AS accumulatedNav,
                   daily_growth_rate AS dailyGrowthRate
            FROM fund_nav
            WHERE fund_id = #{fundId}
            ORDER BY nav_date DESC
            LIMIT 30
            """)
    List<FundNavDTO> selectLatestNavsByFundId(@Param("fundId") Long fundId);
}
