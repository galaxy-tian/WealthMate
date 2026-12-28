package com.example.advisor.portfolio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.portfolio.dto.ProductPerformanceResponse;
import com.example.advisor.portfolio.entity.ProductPerformance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProductPerformanceMapper extends BaseMapper<ProductPerformance> {

    List<ProductPerformanceResponse> selectPerformanceList(@Param("productId") Long productId);
}
