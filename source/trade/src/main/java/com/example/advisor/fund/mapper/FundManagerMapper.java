package com.example.advisor.fund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.fund.entity.FundManager;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FundManagerMapper extends BaseMapper<FundManager> {

    @Select("""
            SELECT fm.manager_name
            FROM fund_manager fm
            INNER JOIN fund_manager_rel fmr ON fm.id = fmr.manager_id
            WHERE fmr.fund_id = #{fundId}
            ORDER BY fmr.current_flag DESC, fmr.start_date DESC, fm.id DESC
            """)
    List<String> selectManagerNamesByFundId(@Param("fundId") Long fundId);
}
