package com.example.advisor.fund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.fund.dto.FundTagDTO;
import com.example.advisor.fund.entity.FundTag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FundTagMapper extends BaseMapper<FundTag> {

    @Select("""
            SELECT ft.id AS tagId,
                   ft.tag_name AS tagName,
                   ft.tag_type AS tagType
            FROM fund_tag ft
            INNER JOIN fund_tag_rel ftr ON ft.id = ftr.tag_id
            WHERE ftr.fund_id = #{fundId}
            ORDER BY ft.id ASC
            """)
    List<FundTagDTO> selectTagsByFundId(@Param("fundId") Long fundId);
}
