package com.example.advisor.factor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.factor.entity.FundStyleProfile;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FundStyleProfileMapper extends BaseMapper<FundStyleProfile> {
    @org.apache.ibatis.annotations.Select("""
        SELECT p.*,p.balanced_score comprehensive_score,
               RANK() OVER(PARTITION BY f.fund_type ORDER BY p.balanced_score DESC) peer_ranking
        FROM fund_style_profile p JOIN ua_fund f ON f.id=p.fund_id
        WHERE p.profile_date=#{date} AND f.status=1 ORDER BY p.fund_id
        """)
    java.util.List<FundStyleProfile> ranked(@org.apache.ibatis.annotations.Param("date") java.time.LocalDate date);
}
