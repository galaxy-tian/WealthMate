package com.example.advisor.factor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.factor.dto.FactorValueQueryRequest;
import com.example.advisor.factor.dto.FactorValueResponse;
import com.example.advisor.factor.entity.FactorValue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FactorValueMapper extends BaseMapper<FactorValue> {

    Page<FactorValueResponse> selectFactorValuePage(Page<FactorValueResponse> page, @Param("query") FactorValueQueryRequest query);
}
