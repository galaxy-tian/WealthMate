package com.example.advisor.factor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.factor.dto.FactorQueryRequest;
import com.example.advisor.factor.dto.FactorResponse;
import com.example.advisor.factor.entity.Factor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FactorMapper extends BaseMapper<Factor> {

    Page<FactorResponse> selectFactorPage(Page<FactorResponse> page, @Param("query") FactorQueryRequest query);

    FactorResponse selectFactorDetail(@Param("factorId") Long factorId);
}
